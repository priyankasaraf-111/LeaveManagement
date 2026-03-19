using ManagerService from './leave-service';

// ── List Report: Table Columns ─────────────────────────────────────
annotate ManagerService.LeaveRequests with @(

    UI.DeleteHidden : true,

    UI.HeaderInfo : {
        TypeName       : 'Leave Request',
        TypeNamePlural : 'Leave Requests',
        Title          : { Value : reason },
        Description    : { Value : status }
    },

    UI.SelectionFields : [ status, employee_ID, startDate ],

    UI.LineItem : [
        { Label : 'Employee',    Value : employee_ID },
        { Label : 'Department',  Value : employee.department },
        { Label : 'Leave Type',  Value : leaveType },
        { Label : 'Start Date',  Value : startDate },
        { Label : 'End Date',    Value : endDate },
        { Label : 'Reason',      Value : reason },
        { $Type : 'UI.DataField', Label : 'Status', Value : status,
          ![@UI.Importance] : #High }
    ],

    // ── Object Page ────────────────────────────────────────────────
    UI.Facets : [
        {
            $Type  : 'UI.ReferenceFacet',
            ID     : 'EmployeeDetailsFacet',
            Label  : 'Employee Details',
            Target : '@UI.FieldGroup#EmployeeDetails'
        },
        {
            $Type  : 'UI.ReferenceFacet',
            ID     : 'LeaveDetailsFacet',
            Label  : 'Leave Details',
            Target : '@UI.FieldGroup#LeaveDetails'
        }
    ],

    UI.FieldGroup #EmployeeDetails : {
        Label : 'Employee Details',
        Data  : [
            { Label : 'Employee Name', Value : employee_ID },
            { Label : 'Email',         Value : employee.email },
            { Label : 'Department',    Value : employee.department }
        ]
    },

    UI.FieldGroup #LeaveDetails : {
        Label : 'Leave Details',
        Data  : [
            { Label : 'Leave Type',   Value : leaveType },
            { Label : 'Start Date',   Value : startDate },
            { Label : 'End Date',     Value : endDate },
            { Label : 'Reason',       Value : reason },
            { Label : 'Status',       Value : status },
            { Label : 'Requested On', Value : createdAt }
        ]
    },

    // ── Object Page Header Toolbar: Approve / Reject ───────────────
    UI.Identification : [
        {
            $Type                   : 'UI.DataFieldForAction',
            Label                   : 'Approve',
            Action                  : 'ManagerService.approve',
            ![@UI.Importance]       : #High,
            ![@Common.IsActionCritical] : true
        },
        {
            $Type                   : 'UI.DataFieldForAction',
            Label                   : 'Reject',
            Action                  : 'ManagerService.rejectLeave',
            ![@UI.Importance]       : #High,
            ![@Common.IsActionCritical] : true
        }
    ]
);

// ── Employee name shown instead of UUID ───────────────────────────
annotate ManagerService.LeaveRequests:employee_ID with @(
    Common.Text            : employee.name,
    Common.TextArrangement : #TextOnly,
    Common.Label           : 'Employee'
);
