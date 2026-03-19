package com.sap.cap.leave_management.handlers;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.sap.cds.ql.Select;
import com.sap.cds.ql.cqn.CqnAnalyzer;
import com.sap.cds.services.ErrorStatuses;
import com.sap.cds.services.ServiceException;
import com.sap.cds.services.cds.CqnService;
import com.sap.cds.services.cds.CdsDeleteEventContext;
import com.sap.cds.services.cds.CdsReadEventContext;
import com.sap.cds.services.handler.EventHandler;
import com.sap.cds.services.handler.annotations.Before;
import com.sap.cds.services.handler.annotations.ServiceName;
import com.sap.cds.services.persistence.PersistenceService;
import com.sap.cds.services.request.UserInfo;

import cds.gen.employeeservice.Employees;
import cds.gen.employeeservice.Employees_;
import cds.gen.employeeservice.LeaveRequests;
import cds.gen.employeeservice.LeaveRequests_;
import cds.gen.employeeservice.EmployeeService_;

@Component
@ServiceName(EmployeeService_.CDS_NAME)
public class LeaveServiceHandler implements EventHandler {

    private final PersistenceService db;
    private final UserInfo userInfo;

    public LeaveServiceHandler(PersistenceService db, UserInfo userInfo) {
        this.db = db;
        this.userInfo = userInfo;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // READ: restrict LeaveRequests to the logged-in employee only
    // ─────────────────────────────────────────────────────────────────────────

    @Before(event = CqnService.EVENT_READ, entity = LeaveRequests_.CDS_NAME)
    public void restrictLeaveRequestsToCurrentEmployee(CdsReadEventContext context) {
        String employeeId = resolveEmployeeId();

        // Check if this is a by-key lookup (e.g. draft open: IsActiveEntity=false,ID=...)
        // targetKeys() returns a map of key-name → value; all non-null means every key is bound.
        com.sap.cds.ql.cqn.CqnSelect original = context.getCqn();
        Map<String, Object> keys = CqnAnalyzer.create(context.getModel())
                .analyze(original)
                .targetKeys();
        boolean isByKey = !keys.isEmpty() && keys.values().stream().allMatch(v -> v != null);
        if (isByKey) {
            // Single-entity read (draft or active) – the key already identifies the record uniquely.
            return;
        }

        // For list reads, append the employee filter so only the current employee's leaves are returned.
        context.setCqn(Select.copy(original).where(l -> l.get("employee_ID").eq(employeeId)));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CREATE: auto-assign employee from logged-in user
    // ─────────────────────────────────────────────────────────────────────────

    @Before(event = CqnService.EVENT_CREATE, entity = LeaveRequests_.CDS_NAME)
    public void validateLeaveRequestOnCreate(LeaveRequests leave) {

        // ✅ Set employee from logged-in user
        setEmployeeFromLoggedInUser(leave);

        validateDates(leave);
        checkOverlappingLeaves(leave);

        leave.setStatus("PENDING");
    }

    // ─────────────────────────────────────────────
    // UPDATE
    // ─────────────────────────────────────────────

    @Before(event = CqnService.EVENT_UPDATE, entity = LeaveRequests_.CDS_NAME)
    public void validateLeaveRequestOnUpdate(LeaveRequests leave) {

        LeaveRequests existing = fetchLeaveRequest(leave.getId());

        if (!"PENDING".equals(existing.getStatus())) {
            throw new ServiceException(ErrorStatuses.CONFLICT,
                    "Cannot modify a leave request that has already been "
                            + existing.getStatus().toLowerCase());
        }

        if (leave.getStartDate() != null || leave.getEndDate() != null) {
            LocalDate startDate = leave.getStartDate() != null ? leave.getStartDate() : existing.getStartDate();
            LocalDate endDate = leave.getEndDate() != null ? leave.getEndDate() : existing.getEndDate();

            if (endDate.isBefore(startDate)) {
                throw new ServiceException(ErrorStatuses.BAD_REQUEST,
                        "End date must be on or after start date");
            }
        }
    }

    // ─────────────────────────────────────────────
    // DELETE
    // ─────────────────────────────────────────────

    @Before(event = CqnService.EVENT_DELETE, entity = LeaveRequests_.CDS_NAME)
    public void validateLeaveRequestOnDelete(CdsDeleteEventContext context) {
        Map<String, Object> keys = CqnAnalyzer.create(context.getModel())
                .analyze(context.getCqn())
                .targetKeys();
        String leaveId = (String) keys.get(LeaveRequests.ID);
        if (leaveId == null) return;

        LeaveRequests existing = fetchLeaveRequest(leaveId);

        if (!"PENDING".equals(existing.getStatus())) {
            throw new ServiceException(ErrorStatuses.CONFLICT,
                    "Cannot delete a leave request that has already been "
                            + existing.getStatus().toLowerCase());
        }
    }

    // ─────────────────────────────────────────────
    // HELPER: Map user → employee
    // ─────────────────────────────────────────────

    /**
     * Resolves the current user's Employee ID from the database.
     *
     * Resolution order:
     *  1. Use the "email" attribute set on the mock user in application.yaml
     *  2. Fall back to deriving "<username>@company.com" if no attribute is set
     */
    private String resolveEmployeeId() {
        String username = userInfo.getName();

        // Prefer the email attribute configured on the mock user
        List<String> emailAttrs = userInfo.getAttributeValues("email");
        String email = (emailAttrs != null && !emailAttrs.isEmpty())
                ? emailAttrs.get(0)
                : username + "@company.com";

        return db.run(
                Select.from(Employees_.class)
                        .where(e -> e.email().eq(email))
        ).first(Employees.class)
         .map(Employees::getId)
         .orElseThrow(() -> new ServiceException(ErrorStatuses.BAD_REQUEST,
                 "No Employee record found for logged-in user: " + username
                         + " (email: " + email + ")"));
    }

    private void setEmployeeFromLoggedInUser(LeaveRequests leave) {
        leave.setEmployeeId(resolveEmployeeId());
    }

    // ─────────────────────────────────────────────
    // VALIDATIONS
    // ─────────────────────────────────────────────

    private void validateDates(LeaveRequests leave) {

        if (leave.getLeaveType() == null || leave.getLeaveType().isBlank()) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST, "Leave type is required");
        }

        if (leave.getStartDate() == null || leave.getEndDate() == null) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST,
                    "Start date and end date are required");
        }

        if (leave.getEndDate().isBefore(leave.getStartDate())) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST,
                    "End date must be on or after start date");
        }

        if (leave.getStartDate().isBefore(LocalDate.now())) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST,
                    "Start date cannot be in the past");
        }
    }

    private void checkOverlappingLeaves(LeaveRequests leave) {

        if (leave.getEmployeeId() == null) {
            throw new ServiceException(ErrorStatuses.BAD_REQUEST,
                    "Employee is required for a leave request");
        }

        List<LeaveRequests> overlapping = db.run(
                Select.from(LeaveRequests_.class)
                        .where(l -> l.employee_ID().eq(leave.getEmployeeId())
                                .and(l.status().ne("REJECTED"))
                                .and(l.startDate().le(leave.getEndDate()))
                                .and(l.endDate().ge(leave.getStartDate()))
                        )
        ).listOf(LeaveRequests.class);

        if (!overlapping.isEmpty()) {
            throw new ServiceException(ErrorStatuses.CONFLICT,
                    "Overlapping leave request exists");
        }
    }

    private LeaveRequests fetchLeaveRequest(String leaveId) {

        return db.run(
                Select.from(LeaveRequests_.class)
                        .where(l -> l.ID().eq(leaveId))
        ).first(LeaveRequests.class)
         .orElseThrow(() ->
                new ServiceException(ErrorStatuses.NOT_FOUND,
                        "Leave request not found"));
    }
}