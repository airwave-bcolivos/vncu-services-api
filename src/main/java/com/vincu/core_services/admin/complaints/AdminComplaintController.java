package com.vincu.core_services.admin.complaints;

import com.vincu.core_services.complaint.dto.AdminComplaintResponse;
import com.vincu.core_services.complaint.service.ComplaintService;
import com.vincu.core_services.jobs.dto.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
class AdminComplaintController {
    private final ComplaintService complaintService;

    @GetMapping("/api/v1/admin/complaints")
    PageResponse<AdminComplaintResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return complaintService.getUnattendedComplaints(page, size);
    }
}
