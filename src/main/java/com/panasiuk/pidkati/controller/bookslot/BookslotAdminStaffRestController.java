package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.StaffMemberDto;
import com.panasiuk.pidkati.service.bookslot.BookslotStaffService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/bookslot/admin/staff")
@RequiredArgsConstructor
public class BookslotAdminStaffRestController {

    private final BookslotStaffService staffService;

    @GetMapping
    public List<StaffMemberDto> list(@RequestParam String workspaceId) {
        return staffService.listForWorkspace(workspaceId);
    }
}