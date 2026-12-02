package com.campuscat.controller;

import com.campuscat.common.Result;
import com.campuscat.dto.CheckinCreateDTO;
import com.campuscat.service.CheckinService;
import com.campuscat.vo.CheckinVO;
import com.campuscat.vo.PageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 投喂打卡接口
 */
@RestController
@RequestMapping("/api/v1/checkins")
@RequiredArgsConstructor
public class CheckinController {

    private final CheckinService checkinService;

    /** 提交打卡 */
    @PostMapping
    public Result<Map<String, Long>> create(@Validated @RequestBody CheckinCreateDTO dto) {
        Long id = checkinService.create(dto);
        Map<String, Long> data = new HashMap<>();
        data.put("id", id);
        return Result.ok(data);
    }

    /** 我的打卡历史 */
    @GetMapping("/my")
    public Result<PageVO<CheckinVO>> my(@RequestParam(defaultValue = "1") Integer page,
                                        @RequestParam(defaultValue = "10") Integer size) {
        return Result.ok(checkinService.my(page, Math.min(size, 50)));
    }

    /** 删除本人打卡记录 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        checkinService.delete(id, false);
        return Result.ok();
    }
}
