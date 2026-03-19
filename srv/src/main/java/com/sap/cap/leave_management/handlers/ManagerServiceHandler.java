package com.sap.cap.leave_management.handlers;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.sap.cds.ql.Select;
import com.sap.cds.ql.Update;
import com.sap.cds.ql.cqn.CqnAnalyzer;
import com.sap.cds.ql.cqn.CqnSelect;
import com.sap.cds.services.ErrorStatuses;
import com.sap.cds.services.EventContext;
import com.sap.cds.services.ServiceException;
import com.sap.cds.services.handler.EventHandler;
import com.sap.cds.services.handler.annotations.On;
import com.sap.cds.services.handler.annotations.ServiceName;
import com.sap.cds.services.persistence.PersistenceService;

import cds.gen.managerservice.LeaveRequests;
import cds.gen.managerservice.LeaveRequests_;
import cds.gen.managerservice.LeaveRequestsApproveContext;
import cds.gen.managerservice.LeaveRequestsRejectLeaveContext;
import cds.gen.managerservice.ManagerService_;

@Component
@ServiceName(ManagerService_.CDS_NAME)
public class ManagerServiceHandler implements EventHandler {

    private final PersistenceService db;

    public ManagerServiceHandler(PersistenceService db) {
        this.db = db;
    }

    // ─── Bound Action: Approve ───────────────────────────────────────────────────

    @On(event = LeaveRequestsApproveContext.CDS_NAME, entity = LeaveRequests_.CDS_NAME)
    public void onApprove(LeaveRequestsApproveContext context) {
        String leaveId = extractLeaveId(context.getCqn(), context);
        LeaveRequests leave = fetchLeaveRequest(leaveId);

        if (!"PENDING".equals(leave.getStatus())) {
            throw new ServiceException(ErrorStatuses.CONFLICT,
                    "Only PENDING leave requests can be approved. Current status: " + leave.getStatus());
        }

        updateLeaveStatus(leaveId, "APPROVED");
        context.getMessages().success("Leave request has been successfully approved.");
        context.setCompleted();
    }

    // ─── Bound Action: Reject ────────────────────────────────────────────────────

    @On(event = LeaveRequestsRejectLeaveContext.CDS_NAME, entity = LeaveRequests_.CDS_NAME)
    public void onReject(LeaveRequestsRejectLeaveContext context) {
        String leaveId = extractLeaveId(context.getCqn(), context);
        LeaveRequests leave = fetchLeaveRequest(leaveId);

        if (!"PENDING".equals(leave.getStatus())) {
            throw new ServiceException(ErrorStatuses.CONFLICT,
                    "Only PENDING leave requests can be rejected. Current status: " + leave.getStatus());
        }

        updateLeaveStatus(leaveId, "REJECTED");
        context.getMessages().success("Leave request has been successfully rejected.");
        context.setCompleted();
    }

    // ─── Private Helpers ─────────────────────────────────────────────────────────

    private LeaveRequests fetchLeaveRequest(String leaveId) {
        return db.run(Select.from(LeaveRequests_.class)
                        .where(l -> l.ID().eq(leaveId)))
                .first(LeaveRequests.class)
                .orElseThrow(() -> new ServiceException(ErrorStatuses.NOT_FOUND, "Leave request not found"));
    }

    private void updateLeaveStatus(String leaveId, String status) {
        db.run(Update.entity(LeaveRequests_.class)
                .where(l -> l.ID().eq(leaveId))
                .data(LeaveRequests.STATUS, status));
    }

    private String extractLeaveId(CqnSelect cqn, EventContext context) {
        Map<String, Object> keys = CqnAnalyzer.create(context.getModel())
                .analyze(cqn)
                .targetKeys();
        return (String) keys.get(LeaveRequests.ID);
    }
}
