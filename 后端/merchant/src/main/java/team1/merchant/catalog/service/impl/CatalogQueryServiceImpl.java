package team1.merchant.catalog.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import team1.merchant.catalog.dto.MenuResponse;
import team1.merchant.catalog.dto.OrderableProduct;
import team1.merchant.catalog.dto.ProductDetailView;
import team1.merchant.catalog.entity.OptionGroup;
import team1.merchant.catalog.entity.Product;
import team1.merchant.catalog.entity.ProductCategory;
import team1.merchant.catalog.entity.ProductOption;
import team1.merchant.catalog.enums.GroupType;
import team1.merchant.catalog.mapper.OptionGroupMapper;
import team1.merchant.catalog.mapper.ProductCategoryMapper;
import team1.merchant.catalog.mapper.ProductMapper;
import team1.merchant.catalog.mapper.ProductOptionMapper;
import team1.merchant.catalog.service.CatalogQueryService;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.port.MerchantBizDatePort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 菜单查询实现。
 *
 * <p>推导规则（4.5.2）：</p>
 * <ul>
 *   <li>手动售空：{@code sold_out_date = 当前营业日}；</li>
 *   <li>自动售空（必选单选组）：可用选项数 = 0；</li>
 *   <li>自动售空（必选多选组）：可用选项数 &lt; 最少选数；</li>
 *   <li>可选组缺料只减少可选项，不影响可售。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class CatalogQueryServiceImpl implements CatalogQueryService {

    private static final String STATUS_ENABLED = "ENABLED";
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final int DEFAULT_MAKE_MINUTES = 5;

    private final ProductCategoryMapper productCategoryMapper;
    private final ProductMapper productMapper;
    private final OptionGroupMapper optionGroupMapper;
    private final ProductOptionMapper productOptionMapper;
    private final MerchantBizDatePort merchantBizDatePort;

    @Override
    public MenuResponse menu(Long merchantId) {
        LocalDate bizDate = merchantBizDatePort.currentBizDate(merchantId);
        List<ProductCategory> categories = productCategoryMapper.selectList(
                new LambdaQueryWrapper<ProductCategory>()
                        .eq(ProductCategory::getMerchantId, merchantId)
                        .orderByAsc(ProductCategory::getSortNo)
                        .orderByAsc(ProductCategory::getId));
        List<Product> products = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getMerchantId, merchantId)
                .eq(Product::getOnShelf, 1)
                .orderByAsc(Product::getSortNo)
                .orderByAsc(Product::getId));
        Map<Long, List<GroupWithOptions>> groups = loadGroups(merchantId, null);

        Map<Long, List<Product>> productsByCategory = new LinkedHashMap<>();
        for (Product product : products) {
            productsByCategory.computeIfAbsent(product.getCategoryId(), key -> new ArrayList<>()).add(product);
        }

        List<MenuResponse.CategoryView> categoryViews = new ArrayList<>();
        for (ProductCategory category : categories) {
            List<Product> categoryProducts = productsByCategory.get(category.getId());
            if (categoryProducts == null || categoryProducts.isEmpty()) {
                continue;
            }
            List<MenuResponse.ProductCard> cards = categoryProducts.stream()
                    .map(product -> toCard(product, groups.getOrDefault(product.getId(), List.of()), bizDate))
                    .toList();
            categoryViews.add(new MenuResponse.CategoryView(
                    category.getId(), category.getName(), category.getSortNo(), cards));
        }
        return new MenuResponse(merchantId, categoryViews);
    }

    @Override
    public ProductDetailView detail(Long merchantId, Long productId) {
        LocalDate bizDate = merchantBizDatePort.currentBizDate(merchantId);
        Product product = productMapper.selectOne(new LambdaQueryWrapper<Product>()
                .eq(Product::getId, productId)
                .eq(Product::getMerchantId, merchantId)
                .eq(Product::getOnShelf, 1)
                .last("limit 1"));
        if (product == null) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        List<GroupWithOptions> groups = loadGroups(merchantId, productId)
                .getOrDefault(productId, List.of());
        boolean soldOut = bizDate.equals(product.getSoldOutDate()) || autoSoldOut(groups, bizDate);

        List<ProductDetailView.OptionGroupView> groupViews = groups.stream()
                .map(group -> new ProductDetailView.OptionGroupView(
                        group.group().getId(),
                        group.group().getName(),
                        group.group().getGroupType(),
                        isRequired(group.group()),
                        group.group().getMinSelect(),
                        group.group().getMaxSelect(),
                        group.options().stream()
                                .filter(option -> STATUS_ENABLED.equals(option.getStatus()))
                                .map(option -> new ProductDetailView.OptionView(
                                        option.getId(),
                                        option.getName(),
                                        option.getAddPrice(),
                                        bizDate.equals(option.getShortageDate()),
                                        true))
                                .toList()))
                .toList();
        return new ProductDetailView(
                product.getId(),
                product.getCategoryId(),
                product.getName(),
                product.getImageUrl(),
                product.getDescription(),
                product.getBasePrice(),
                product.getMakeMinutes(),
                soldOut,
                groupViews);
    }

    @Override
    public ProductDetailView.OptionView option(Long merchantId, Long optionId) {
        ProductOption option = productOptionMapper.selectOne(new LambdaQueryWrapper<ProductOption>()
                .eq(ProductOption::getId, optionId)
                .eq(ProductOption::getMerchantId, merchantId)
                .last("limit 1"));
        if (option == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "选项不存在");
        }
        LocalDate bizDate = merchantBizDatePort.currentBizDate(merchantId);
        return new ProductDetailView.OptionView(
                option.getId(),
                option.getName(),
                option.getAddPrice(),
                bizDate.equals(option.getShortageDate()),
                STATUS_ENABLED.equals(option.getStatus()));
    }

    @Override
    public OrderableProduct resolveForOrder(Long merchantId, Long productId, List<Long> optionIds) {
        LocalDate bizDate = merchantBizDatePort.currentBizDate(merchantId);
        Product product = productMapper.selectOne(new LambdaQueryWrapper<Product>()
                .eq(Product::getId, productId)
                .eq(Product::getMerchantId, merchantId)
                .eq(Product::getOnShelf, 1)
                .last("limit 1"));
        if (product == null) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND, "商品已下架或不存在");
        }
        if (bizDate.equals(product.getSoldOutDate())) {
            throw new BizException(ErrorCode.PRODUCT_SOLD_OUT);
        }

        List<GroupWithOptions> groups = loadGroups(merchantId, productId)
                .getOrDefault(productId, List.of());
        if (autoSoldOut(groups, bizDate)) {
            throw new BizException(ErrorCode.PRODUCT_SOLD_OUT);
        }

        Map<Long, ProductOption> optionById = new HashMap<>();
        Map<Long, GroupWithOptions> groupByOption = new HashMap<>();
        for (GroupWithOptions group : groups) {
            for (ProductOption option : group.options()) {
                optionById.put(option.getId(), option);
                groupByOption.put(option.getId(), group);
            }
        }

        Set<Long> selectedIds = new LinkedHashSet<>(optionIds == null ? List.of() : optionIds);
        Map<Long, List<ProductOption>> selectedByGroup = new LinkedHashMap<>();
        for (Long optionId : selectedIds) {
            ProductOption option = optionById.get(optionId);
            if (option == null) {
                throw new BizException(ErrorCode.OPTION_SHORTAGE, "选项不存在或不属于该商品");
            }
            if (!STATUS_ENABLED.equals(option.getStatus())) {
                throw new BizException(ErrorCode.OPTION_SHORTAGE, "选项已停用：" + option.getName());
            }
            if (bizDate.equals(option.getShortageDate())) {
                throw new BizException(ErrorCode.OPTION_SHORTAGE, "所选选项今日缺料：" + option.getName());
            }
            GroupWithOptions group = groupByOption.get(optionId);
            selectedByGroup.computeIfAbsent(group.group().getId(), key -> new ArrayList<>()).add(option);
        }

        validateSelection(groups, selectedByGroup);

        List<OrderableProduct.SelectedOption> selectedOptions = new ArrayList<>();
        BigDecimal optionAmount = ZERO;
        for (GroupWithOptions group : groups) {
            for (ProductOption option : selectedByGroup.getOrDefault(group.group().getId(), List.of())) {
                selectedOptions.add(new OrderableProduct.SelectedOption(
                        group.group().getId(),
                        group.group().getName(),
                        group.group().getGroupType(),
                        option.getId(),
                        option.getName(),
                        option.getAddPrice()));
                optionAmount = optionAmount.add(option.getAddPrice());
            }
        }
        int makeMinutes = product.getMakeMinutes() == null ? DEFAULT_MAKE_MINUTES : product.getMakeMinutes();
        return new OrderableProduct(
                product.getId(),
                product.getName(),
                product.getBasePrice(),
                makeMinutes,
                optionAmount,
                product.getBasePrice().add(optionAmount),
                selectedOptions);
    }

    // ===================== 推导与校验 =====================

    private void validateSelection(List<GroupWithOptions> groups, Map<Long, List<ProductOption>> selectedByGroup) {
        for (GroupWithOptions group : groups) {
            OptionGroup entity = group.group();
            List<ProductOption> selected = selectedByGroup.getOrDefault(entity.getId(), List.of());
            boolean required = isRequired(entity);
            if (GroupType.SINGLE.name().equals(entity.getGroupType())) {
                if (required && selected.size() != 1) {
                    throw new BizException(ErrorCode.PARAM_INVALID, "请选择" + entity.getName());
                }
                if (!required && selected.size() > 1) {
                    throw new BizException(ErrorCode.PARAM_INVALID, entity.getName() + "只能选择一项");
                }
            } else {
                int min = entity.getMinSelect() == null ? 0 : entity.getMinSelect();
                int max = entity.getMaxSelect() == null ? 0 : entity.getMaxSelect();
                if (required) {
                    min = Math.max(min, 1);
                }
                if (selected.size() < min) {
                    throw new BizException(ErrorCode.PARAM_INVALID,
                            entity.getName() + "至少选择 " + min + " 项");
                }
                if (max > 0 && selected.size() > max) {
                    throw new BizException(ErrorCode.PARAM_INVALID,
                            entity.getName() + "最多选择 " + max + " 项");
                }
            }
        }
    }

    private boolean autoSoldOut(List<GroupWithOptions> groups, LocalDate bizDate) {
        for (GroupWithOptions group : groups) {
            OptionGroup entity = group.group();
            if (!isRequired(entity)) {
                continue;
            }
            long available = availableOptions(group.options(), bizDate).size();
            if (GroupType.SINGLE.name().equals(entity.getGroupType())) {
                if (available == 0) {
                    return true;
                }
            } else {
                int min = entity.getMinSelect() == null ? 0 : entity.getMinSelect();
                if (available < Math.max(min, 1)) {
                    return true;
                }
            }
        }
        return false;
    }

    private List<ProductOption> availableOptions(List<ProductOption> options, LocalDate bizDate) {
        return options.stream()
                .filter(option -> STATUS_ENABLED.equals(option.getStatus()))
                .filter(option -> !bizDate.equals(option.getShortageDate()))
                .toList();
    }

    /**
     * 起价 = 基础价 + 必选组的最低加价（3.3.1）。
     */
    private BigDecimal priceFrom(Product product, List<GroupWithOptions> groups, LocalDate bizDate) {
        BigDecimal extra = ZERO;
        for (GroupWithOptions group : groups) {
            OptionGroup entity = group.group();
            if (!isRequired(entity)) {
                continue;
            }
            List<ProductOption> available = availableOptions(group.options(), bizDate).stream()
                    .sorted(Comparator.comparing(ProductOption::getAddPrice))
                    .toList();
            if (GroupType.SINGLE.name().equals(entity.getGroupType())) {
                if (!available.isEmpty()) {
                    extra = extra.add(available.get(0).getAddPrice());
                }
            } else {
                int min = Math.max(entity.getMinSelect() == null ? 0 : entity.getMinSelect(), 1);
                for (int i = 0; i < Math.min(min, available.size()); i++) {
                    extra = extra.add(available.get(i).getAddPrice());
                }
            }
        }
        return product.getBasePrice().add(extra);
    }

    private MenuResponse.ProductCard toCard(Product product, List<GroupWithOptions> groups, LocalDate bizDate) {
        boolean soldOut = bizDate.equals(product.getSoldOutDate()) || autoSoldOut(groups, bizDate);
        return new MenuResponse.ProductCard(
                product.getId(),
                product.getName(),
                product.getImageUrl(),
                product.getDescription(),
                priceFrom(product, groups, bizDate),
                product.getMakeMinutes(),
                product.getSalesCount(),
                soldOut);
    }

    private boolean isRequired(OptionGroup group) {
        return Integer.valueOf(1).equals(group.getRequired());
    }

    private Map<Long, List<GroupWithOptions>> loadGroups(Long merchantId, Long productId) {
        List<OptionGroup> groups = optionGroupMapper.selectList(new LambdaQueryWrapper<OptionGroup>()
                .eq(OptionGroup::getMerchantId, merchantId)
                .eq(productId != null, OptionGroup::getProductId, productId)
                .orderByAsc(OptionGroup::getSortNo));
        if (groups.isEmpty()) {
            return Map.of();
        }
        List<Long> groupIds = groups.stream().map(OptionGroup::getId).toList();
        List<ProductOption> options = productOptionMapper.selectList(new LambdaQueryWrapper<ProductOption>()
                .in(ProductOption::getGroupId, groupIds)
                .orderByAsc(ProductOption::getSortNo));
        Map<Long, List<ProductOption>> optionsByGroup = new LinkedHashMap<>();
        for (ProductOption option : options) {
            optionsByGroup.computeIfAbsent(option.getGroupId(), key -> new ArrayList<>()).add(option);
        }
        Map<Long, List<GroupWithOptions>> result = new LinkedHashMap<>();
        for (OptionGroup group : groups) {
            result.computeIfAbsent(group.getProductId(), key -> new ArrayList<>())
                    .add(new GroupWithOptions(group, optionsByGroup.getOrDefault(group.getId(), List.of())));
        }
        return result;
    }

    private record GroupWithOptions(OptionGroup group, List<ProductOption> options) {
    }
}
