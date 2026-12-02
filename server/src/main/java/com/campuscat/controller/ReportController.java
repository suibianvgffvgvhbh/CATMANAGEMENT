package com.campuscat.controller;

import com.campuscat.common.Result;
import com.campuscat.dto.ReportCreateDTO;
import com.campuscat.dto.ReportHandleDTO;
import com.campuscat.security.RequireAdmin;
import com.campuscat.service.ReportService;
import com.campuscat.vo.PageVO;
import com.campuscat.vo.ReportVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * UGC 内容举报接口：用户提交 + 管理端处理闭环。
 * /api/v1/reports/**         需登录
 * /api/v1/admin/reports/**   需管理员
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    /** 提交举报 */
    @PostMapping("/reports")
    public Result<Map<String, Long>> create(@Validated @RequestBody ReportCreateDTO dto) {
        Long id = reportService.create(dto);
        Map<String, Long> data = new HashMap<>();
        data.put("id", id);
        return Result.ok(data);
    }

    /** 我的举报及处理结果 */
    @GetMapping("/reports/my")
    public Result<PageVO<ReportVO>> my(@RequestParam(defaultValue = "1") Integer page,
                                       @RequestParam(defaultValue = "10") Integer size) {
        return Result.ok(reportService.my(page, Math.min(size, 50)));
    }

    /** 管理端：举报列表，status 不传=全部 */
    @RequireAdmin
    @GetMapping("/admin/reports")
    public Result<PageVO<ReportVO>> adminList(@RequestParam(required = false) Integer status,
                                              @RequestParam(defaultValue = "1") Integer page,
                                              @RequestParam(defaultValue = "20") Integer size) {
        return Result.ok(reportService.adminList(status, page, Math.min(size, 50)));
    }

    /** 管理端：处理举报 */
    @RequireAdmin
    @PostMapping("/admin/reports/{id}/handle")
    public Result<Void> handle(@PathVariable Long id, @Validated @RequestBody ReportHandleDTO dto) {
        reportService.handle(id, dto);
        return Result.ok();
    }
}
