package com.sap.cap.leave_management.handlers;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Component;

import com.sap.cds.ql.Select;
import com.sap.cds.services.ErrorStatuses;
import com.sap.cds.services.ServiceException;
import com.sap.cds.services.cds.CqnService;
import com.sap.cds.services.handler.EventHandler;
import com.sap.cds.services.handler.annotations.Before;
import com.sap.cds.services.handler.annotations.ServiceName;
import com.sap.cds.services.persistence.PersistenceService;

import cds.gen.employeeservice.LeaveRequests;
import cds.gen.employeeservice.LeaveRequests_;
import cds.gen.employeeservice.EmployeeService_;

@Component
@ServiceName(EmployeeService_.CDS_NAME)
public class LeaveServiceHandler implements EventHandler {

    private final PersistenceService db;

    public LeaveServiceHandler(PersistenceService db) {
        this.db = db;
    }

    // ─── Validation: Before CREATE ───────────────────────────────────────────────

    @Before(event = CqnService.EVENT_CREATE, entity = LeaveRequests_.CDS_NAME)
    public void validateLeaveRequestOnCreate(LeaveRequests leave) {
        validateDates(leave);
        checkOverlappingLeaves(leave);

        // Force status to PENDING on creation
        leave.setStatus("PENDING");
    }

    // ─── Validation: Before UPDATE ───────────────────────────────────────────────

    @Before(event = CqnService.EVENT_UPDATE, entity = LeaveRequests_.CDS_NAME)
    public void validateLeaveRequestOnUpdate(LeaveRequests leave) {
        // If dates are being updated, re-validate
        if (leave.getStartDate() != null || leave.getEndDate() != null) {
            // Fetch existing record to fill in any missing date for validation
            LeaveRequests existing = fetchLeaveRequest(leave.getId());

            LocalDate startDate = leave.getStartDate() != null ? leave.getStartDate() : existing.getStartDate();
            LocalDate endDate = leave.getEndDate() != null ? leave.getEndDate() : existing.getEndDate();

            if (endDate.isBefore(startDate)) {
                throw new ServiceException(ErrorStatuses.BAD_REQUEST, "End date must be on or after start date");
            }

            // Prevent modifications to approved or rejected leaves
            if (!"PENDING".equals(existing.getStatus())) {
                throw new ServiceException(ErrorStatuses.CONFLICT,
                        "Cannot modify a leave request that has already been " + existing.getStatus().toLowerCase());
            }
        }
    }

    // ─── Private Helpers ─────────────────────────────────────────────────────────

    /**
     * Validates that start/end dates are present, logically ordered,
     * and not in the past.
     */
    private void validateDates(LeaveRequests leave) {
        if (leave.getLeaveType() == null || leave.getLeaveType().isBlank()) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST, "Leave type is required");
        }
        if (leave.getStartDate() == null || leave.getEndDate() == null) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST, "Start date and end date are required");
        }
        if (leave.getEndDate().isBefore(leave.getStartDate())) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST, "End date must be on or after start date");
        }
        if (leave.getStartDate().isBefore(LocalDate.now())) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST, "Start date cannot be in the past");
        }
    }

    /**
     * Checks whether the employee already has an approved or pending leave
     * that overlaps with the requested date range.
     */
    private void checkOverlappingLeaves(LeaveRequests leave) {
        if (leave.getEmployeeId() == null) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST, "Employee is required for a leave request");
        }

        List<LeaveRequests> overlapping = db
                .run(Select.from(LeaveRequests_.class)
                        .where(l -> l.employee_ID().eq(leave.getEmployeeId())
                                .and(l.status().ne("REJECTED"))
                                .and(l.startDate().le(leave.getEndDate()))
                                .and(l.endDate().ge(leave.getStartDate()))))
                .listOf(LeaveRequests.class);

        if (!overlapping.isEmpty()) {
            throw new ServiceException(ErrorStatuses.CONFLICT,
                    "Employee already has an overlapping leave request in the selected date range");
        }
    }

    /**
     * Fetches a single active LeaveRequest by ID; throws 404 if not found.
     * Searches both active and draft rows (IsActiveEntity true or false).
     */
    private LeaveRequests fetchLeaveRequest(String leaveId) {
        return db.run(Select.from(LeaveRequests_.class)
                        .where(l -> l.ID().eq(leaveId)
                                .and(l.IsActiveEntity().eq(true))))
                .first(LeaveRequests.class)
                .orElseGet(() -> db.run(Select.from(LeaveRequests_.class)
                        .where(l -> l.ID().eq(leaveId)
                                .and(l.IsActiveEntity().eq(false))))
                        .first(LeaveRequests.class)
                        .orElseThrow(() -> new ServiceException(ErrorStatuses.NOT_FOUND, "Leave request not found")));
    }
}
