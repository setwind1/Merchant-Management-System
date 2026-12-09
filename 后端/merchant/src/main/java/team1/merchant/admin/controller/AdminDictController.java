package team1.merchant.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.admin.entity.SysDict;
import team1.merchant.admin.service.DictService;
import team1.merchant.common.api.Result;

import java.util.List;

/**
 * 管理端字典接口（只读）。
 */
@Tag(name = "管理端 · 字典")
@RestController
@RequestMapping("/api/admin/dicts")
@RequiredArgsConstructor
public class AdminDictController {

    private final DictService dictService;

    @Operation(summary = "字典列表", description = "type=MERCHANT_CATEGORY 主营品类，type=BUSINESS_AREA 经营区域")
    @GetMapping
    public Result<List<SysDict>> list(@RequestParam(required = false) String type) {
        return Result.ok(dictService.list(type));
    }
}
