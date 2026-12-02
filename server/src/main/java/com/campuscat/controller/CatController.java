package com.campuscat.controller;

import com.campuscat.common.Result;
import com.campuscat.dto.CatSaveDTO;
import com.campuscat.service.CatService;
import com.campuscat.vo.CatVO;
import com.campuscat.vo.PageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 猫咪档案接口
 */
@RestController
@RequestMapping("/api/v1/cats")
@RequiredArgsConstructor
public class CatController {

    private final CatService catService;

    /** 公开图鉴（仅已上架） */
    @GetMapping
    public Result<PageVO<CatVO>> list(@RequestParam(required = false) String keyword,
                                      @RequestParam(defaultValue = "1") Integer page,
                                      @RequestParam(defaultValue = "10") Integer size) {
        return Result.ok(catService.list(keyword, page, Math.min(size, 50)));
    }

    /** 猫咪详情 + 关联上报 */
    @GetMapping("/{id}")
    public Result<CatVO> detail(@PathVariable Long id) {
        return Result.ok(catService.detail(id));
    }

    /** 新建档案（待审核） */
    @PostMapping
    public Result<Map<String, Long>> create(@Validated @RequestBody CatSaveDTO dto) {
        Long id = catService.create(dto);
        Map<String, Long> data = new HashMap<>();
        data.put("id", id);
        return Result.ok(data);
    }

    /** 更新档案（本人/管理员） */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Validated @RequestBody CatSaveDTO dto) {
        catService.update(id, dto);
        return Result.ok();
    }

    /** 我提交的档案及状态 */
    @GetMapping("/my")
    public Result<PageVO<CatVO>> my(@RequestParam(defaultValue = "1") Integer page,
                                    @RequestParam(defaultValue = "10") Integer size) {
        return Result.ok(catService.my(page, Math.min(size, 50)));
    }
}
