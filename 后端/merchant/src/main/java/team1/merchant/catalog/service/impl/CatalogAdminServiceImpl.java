package team1.merchant.catalog.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team1.merchant.catalog.dto.AdminProductView;
import team1.merchant.catalog.dto.CategorySaveRequest;
import team1.merchant.catalog.dto.OptionGroupSaveRequest;
import team1.merchant.catalog.dto.ProductDetailView;
import team1.merchant.catalog.dto.ProductSaveRequest;
import team1.merchant.catalog.entity.OptionGroup;
import team1.merchant.catalog.entity.Product;
import team1.merchant.catalog.entity.ProductCategory;
import team1.merchant.catalog.entity.ProductOption;
import team1.merchant.catalog.enums.GroupType;
import team1.merchant.catalog.mapper.OptionGroupMapper;
import team1.merchant.catalog.mapper.ProductCategoryMapper;
import team1.merchant.catalog.mapper.ProductMapper;
import team1.merchant.catalog.mapper.ProductOptionMapper;
import team1.merchant.catalog.service.CatalogAdminService;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.port.MerchantBizDatePort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商家端菜单维护实现。
 *
 * <p>售空与缺料都按<b>营业日</b>写入（{@code sold_out_date} / {@code shortage_date}），
 * 查询时比较营业日即可，不做零点清零任务（6.6、D-16）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CatalogAdminServiceImpl implements CatalogAdminService {

    private static final int DEFAULT_MAKE_MINUTES = 5;
    private static final int MAX_MAKE_MINUTES = 240;

    private final ProductCategoryMapper productCategoryMapper;
    private final ProductMapper productMapper;
    private final OptionGroupMapper optionGroupMapper;
    private final ProductOptionMapper productOptionMapper;
    private final MerchantBizDatePort merchantBizDatePort;

    // ===================== 分类 =====================

    @Override
    public List<ProductCategory> listCategories(Long merchantId) {
        return productCategoryMapper.selectList(new LambdaQueryWrapper<ProductCategory>()
                .eq(ProductCategory::getMerchantId, merchantId)
                .orderByAsc(ProductCategory::getSortNo)
                .orderByAsc(ProductCategory::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductCategory createCategory(Long merchantId, CategorySaveRequest request) {
        ProductCategory category = new ProductCategory();
        category.setMerchantId(merchantId);
        category.setName(request.name().trim());
        category.setSortNo(request.sortNo() == null ? 0 : request.sortNo());
        productCategoryMapper.insert(category);
        return category;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(Long merchantId, Long categoryId, CategorySaveRequest request) {
        ProductCategory category = requireCategory(merchantId, categoryId);
        category.setName(request.name().trim());
        if (request.sortNo() != null) {
            category.setSortNo(request.sortNo());
        }
        productCategoryMapper.updateById(category);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long merchantId, Long categoryId) {
        requireCategory(merchantId, categoryId);
        Long productCount = productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getMerchantId, merchantId)
                .eq(Product::getCategoryId, categoryId));
        if (productCount != null && productCount > 0) {
            throw new BizException(ErrorCode.CATEGORY_NOT_EMPTY);
        }
        productCategoryMapper.deleteById(categoryId);
    }

    // ===================== 商品 =====================

    @Override
    public List<AdminProductView> listProducts(Long merchantId, Long categoryId) {
        List<Product> products = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getMerchantId, merchantId)
                .eq(categoryId != null, Product::getCategoryId, categoryId)
                .orderByAsc(Product::getSortNo)
                .orderByAsc(Product::getId));
        Map<Long, List<GroupWithOptions>> groups = loadGroups(merchantId, null);
        LocalDate bizDate = merchantBizDatePort.currentBizDate(merchantId);
        return products.stream()
                .map(product -> toAdminView(product, groups.getOrDefault(product.getId(), List.of()), bizDate))
                .toList();
    }

    @Override
    public AdminProductView getProduct(Long merchantId, Long productId) {
        Product product = requireProduct(merchantId, productId);
        Map<Long, List<GroupWithOptions>> groups = loadGroups(merchantId, productId);
        return toAdminView(product, groups.getOrDefault(productId, List.of()),
                merchantBizDatePort.currentBizDate(merchantId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createProduct(Long merchantId, ProductSaveRequest request) {
        requireCategory(merchantId, request.categoryId());
        Product product = new Product();
        product.setMerchantId(merchantId);
        applyProduct(product, request);
        product.setSalesCount(0);
        productMapper.insert(product);
        return product.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProduct(Long merchantId, Long productId, ProductSaveRequest request) {
        Product product = requireProduct(merchantId, productId);
        if (!product.getCategoryId().equals(request.categoryId())) {
            requireCategory(merchantId, request.categoryId());
        }
        applyProduct(product, request);
        productMapper.updateById(product);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteProduct(Long merchantId, Long productId) {
        requireProduct(merchantId, productId);
        productMapper.deleteById(productId);
        optionGroupMapper.delete(new LambdaQueryWrapper<OptionGroup>()
                .eq(OptionGroup::getProductId, productId));
        productOptionMapper.delete(new LambdaQueryWrapper<ProductOption>()
                .eq(ProductOption::getProductId, productId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setOnShelf(Long merchantId, Long productId, boolean onShelf) {
        requireProduct(merchantId, productId);
        productMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, productId)
                .eq(Product::getMerchantId, merchantId)
                .set(Product::getOnShelf, onShelf ? 1 : 0));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setSoldOut(Long merchantId, Long productId, boolean soldOut) {
        requireProduct(merchantId, productId);
        LocalDate bizDate = merchantBizDatePort.currentBizDate(merchantId);
        productMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, productId)
                .eq(Product::getMerchantId, merchantId)
                .set(Product::getSoldOutDate, soldOut ? bizDate : null));
    }

    // ===================== 选项 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveOptionGroups(Long merchantId, Long productId,
                                 List<OptionGroupSaveRequest.GroupItem> groups) {
        requireProduct(merchantId, productId);
        validateGroups(groups);

        // 整组覆盖：逻辑删除旧组与旧选项，再按请求重建
        List<OptionGroup> oldGroups = optionGroupMapper.selectList(new LambdaQueryWrapper<OptionGroup>()
                .eq(OptionGroup::getProductId, productId));
        if (!oldGroups.isEmpty()) {
            List<Long> oldGroupIds = oldGroups.stream().map(OptionGroup::getId).toList();
            productOptionMapper.delete(new LambdaQueryWrapper<ProductOption>()
                    .in(ProductOption::getGroupId, oldGroupIds));
            optionGroupMapper.delete(new LambdaQueryWrapper<OptionGroup>()
                    .eq(OptionGroup::getProductId, productId));
        }

        if (groups == null) {
            return;
        }
        for (OptionGroupSaveRequest.GroupItem item : groups) {
            OptionGroup group = new OptionGroup();
            group.setProductId(productId);
            group.setMerchantId(merchantId);
            group.setName(item.name().trim());
            GroupType groupType = GroupType.parse(item.groupType());
            group.setGroupType(groupType.name());
            group.setRequired(Boolean.FALSE.equals(item.required()) ? 0 : 1);
            group.setMinSelect(normalizeMin(groupType, item));
            group.setMaxSelect(item.maxSelect() == null ? 0 : Math.max(item.maxSelect(), 0));
            group.setSortNo(item.sortNo() == null ? 0 : item.sortNo());
            optionGroupMapper.insert(group);

            int optionSort = 0;
            for (OptionGroupSaveRequest.OptionItem optionItem : item.options()) {
                ProductOption option = new ProductOption();
                option.setGroupId(group.getId());
                option.setProductId(productId);
                option.setMerchantId(merchantId);
                option.setName(optionItem.name().trim());
                option.setAddPrice(optionItem.addPrice());
                option.setSortNo(optionItem.sortNo() == null ? optionSort : optionItem.sortNo());
                option.setStatus(Boolean.FALSE.equals(optionItem.enabled()) ? "DISABLED" : "ENABLED");
                productOptionMapper.insert(option);
                optionSort++;
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setOptionShortage(Long merchantId, Long optionId, boolean shortage) {
        ProductOption option = productOptionMapper.selectOne(new LambdaQueryWrapper<ProductOption>()
                .eq(ProductOption::getId, optionId)
                .eq(ProductOption::getMerchantId, merchantId)
                .last("limit 1"));
        if (option == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "选项不存在");
        }
        LocalDate bizDate = merchantBizDatePort.currentBizDate(merchantId);
        productOptionMapper.update(null, new LambdaUpdateWrapper<ProductOption>()
                .eq(ProductOption::getId, optionId)
                .eq(ProductOption::getMerchantId, merchantId)
                .set(ProductOption::getShortageDate, shortage ? bizDate : null));
    }

    @Override
    public void increaseSales(Long productId, int quantity) {
        if (productId == null || quantity <= 0) {
            return;
        }
        // 销量是冗余字段，必须原子自增；这里用 SQL 表达式避免先查后改
        productMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, productId)
                .setSql("sales_count = sales_count + " + quantity));
    }

    // ===================== 内部方法 =====================

    private ProductCategory requireCategory(Long merchantId, Long categoryId) {
        ProductCategory category = productCategoryMapper.selectOne(new LambdaQueryWrapper<ProductCategory>()
                .eq(ProductCategory::getId, categoryId)
                .eq(ProductCategory::getMerchantId, merchantId)
                .last("limit 1"));
        if (category == null) {
            throw new BizException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        return category;
    }

    private Product requireProduct(Long merchantId, Long productId) {
        Product product = productMapper.selectOne(new LambdaQueryWrapper<Product>()
                .eq(Product::getId, productId)
                .eq(Product::getMerchantId, merchantId)
                .last("limit 1"));
        if (product == null) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        return product;
    }

    private void applyProduct(Product product, ProductSaveRequest request) {
        product.setName(request.name().trim());
        product.setImageUrl(request.imageUrl());
        product.setDescription(request.description());
        product.setBasePrice(request.basePrice());
        int makeMinutes = request.makeMinutes() == null ? DEFAULT_MAKE_MINUTES : request.makeMinutes();
        product.setMakeMinutes(Math.min(makeMinutes, MAX_MAKE_MINUTES));
        product.setCategoryId(request.categoryId());
        product.setSortNo(request.sortNo() == null ? 0 : request.sortNo());
        product.setOnShelf(request.onShelf() == null || request.onShelf() ? 1 : 0);
    }

    /**
     * 读该商家的选项组与选项；productId 为空表示读全部。
     */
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

    private AdminProductView toAdminView(Product product, List<GroupWithOptions> groups, LocalDate bizDate) {
        List<ProductDetailView.OptionGroupView> groupViews = groups.stream()
                .map(group -> new ProductDetailView.OptionGroupView(
                        group.group().getId(),
                        group.group().getName(),
                        group.group().getGroupType(),
                        Integer.valueOf(1).equals(group.group().getRequired()),
                        group.group().getMinSelect(),
                        group.group().getMaxSelect(),
                        group.options().stream()
                                .map(option -> new ProductDetailView.OptionView(
                                        option.getId(),
                                        option.getName(),
                                        option.getAddPrice(),
                                        bizDate.equals(option.getShortageDate()),
                                        "ENABLED".equals(option.getStatus())))
                                .toList()))
                .toList();
        return new AdminProductView(
                product.getId(),
                product.getCategoryId(),
                product.getName(),
                product.getImageUrl(),
                product.getDescription(),
                product.getBasePrice(),
                product.getMakeMinutes(),
                product.getSortNo(),
                Integer.valueOf(1).equals(product.getOnShelf()),
                bizDate.equals(product.getSoldOutDate()),
                product.getSalesCount(),
                groupViews);
    }

    private void validateGroups(List<OptionGroupSaveRequest.GroupItem> groups) {
        if (groups == null) {
            return;
        }
        for (OptionGroupSaveRequest.GroupItem item : groups) {
            GroupType groupType = GroupType.parse(item.groupType());
            boolean required = !Boolean.FALSE.equals(item.required());
            List<OptionGroupSaveRequest.OptionItem> options = item.options();
            if (options == null || options.isEmpty()) {
                if (required) {
                    // 4.4.3：必选组至少包含 1 个选项，否则商品无法下单
                    throw new BizException(ErrorCode.OPTION_CONFIG_INVALID, "必选组至少需要一个选项：" + item.name());
                }
                continue;
            }
            for (OptionGroupSaveRequest.OptionItem option : options) {
                if (option.addPrice() == null || option.addPrice().compareTo(BigDecimal.ZERO) < 0) {
                    throw new BizException(ErrorCode.OPTION_CONFIG_INVALID, "选项加价不能为负：" + option.name());
                }
            }
            if (groupType == GroupType.MULTI) {
                int min = item.minSelect() == null ? 0 : item.minSelect();
                int max = item.maxSelect() == null ? 0 : item.maxSelect();
                if (min < 0 || max < 0) {
                    throw new BizException(ErrorCode.OPTION_CONFIG_INVALID, "最少/最多选择数不能为负");
                }
                if (max > 0 && min > max) {
                    throw new BizException(ErrorCode.OPTION_CONFIG_INVALID, "最少选择数不能大于最多选择数");
                }
                if (min > options.size()) {
                    throw new BizException(ErrorCode.OPTION_CONFIG_INVALID, "最少选择数不能大于选项总数");
                }
                if (required && min < 1) {
                    throw new BizException(ErrorCode.OPTION_CONFIG_INVALID, "必选多选组的最少选择数至少为 1");
                }
            }
        }
    }

    private int normalizeMin(GroupType groupType, OptionGroupSaveRequest.GroupItem item) {
        if (groupType == GroupType.SINGLE) {
            return 1;
        }
        int min = item.minSelect() == null ? 0 : item.minSelect();
        boolean required = !Boolean.FALSE.equals(item.required());
        return required ? Math.max(min, 1) : Math.max(min, 0);
    }

    /**
     * 一个选项组及其选项。
     */
    private record GroupWithOptions(OptionGroup group, List<ProductOption> options) {
    }
}
