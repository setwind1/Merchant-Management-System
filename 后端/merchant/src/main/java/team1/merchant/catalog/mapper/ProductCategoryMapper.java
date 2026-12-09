package team1.merchant.catalog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import team1.merchant.catalog.entity.ProductCategory;

/**
 * 商品分类 Mapper。
 */
@Mapper
public interface ProductCategoryMapper extends BaseMapper<ProductCategory> {
}
