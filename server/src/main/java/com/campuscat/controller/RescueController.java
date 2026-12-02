package com.campuscat.controller;

import com.campuscat.common.Result;
import com.campuscat.dto.RescueCreateDTO;
import com.campuscat.service.RescueService;
import com.campuscat.vo.PageVO;
import com.campuscat.vo.RescueVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 求助上报接口
 */
@RestController
@RequestMapping("/api/v1/rescues")
@RequiredArgsConstructor
public class RescueController {

    private final RescueService rescueService;

    /** 提交求助上报 */
    @PostMapping
    public Result<Map<String, Long>> create(@Validated @RequestBody RescueCreateDTO dto) {
        Long id = rescueService.create(dto);
        Map<String, Long> data = new HashMap<>();
        data.put("id", id);
        return Result.ok(data);
    }

    /** 我的上报及状态 */
    @GetMapping("/my")
    public Result<PageVO<RescueVO>> my(@RequestParam(defaultValue = "1") Integer page,
                                       @RequestParam(defaultValue = "10") Integer size) {
        return Result.ok(rescueService.my(page, Math.min(size, 50)));
    }
}
