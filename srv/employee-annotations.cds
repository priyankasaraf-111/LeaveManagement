using EmployeeService from './leave-service';

// ── List Report: Table Columns ─────────────────────────────────────
annotate EmployeeService.LeaveRequests with @(

    UI.HeaderInfo : {
        TypeName       : 'Leave Request',
        TypeNamePlural : 'Leave Requests',
        Title          : { Value : leaveType },
        Description    : { Value : status }
    },

    UI.SelectionFields : [ leaveType, status, startDate ],

    UI.LineItem : [
        { Label : 'Leave Type',  Value : leaveType },
        { Label : 'Start Date',  Value : startDate },
        { Label : 'End Date',    Value : endDate },
        { Label : 'Reason',      Value : reason },
        { $Type : 'UI.DataField', Label : 'Status', Value : status,
          ![@UI.Importance] : #High },
        { Label : 'Created On',  Value : createdAt }
    ],

    // ── Object Page ────────────────────────────────────────────────
    UI.Facets : [
        {
            $Type  : 'UI.ReferenceFacet',
            ID     : 'LeaveDetailsFacet',
            Label  : 'Leave Details',
            Target : '@UI.FieldGroup#LeaveDetails'
        },
        {
            $Type  : 'UI.ReferenceFacet',
            ID     : 'StatusFacet',
            Label  : 'Status Information',
            Target : '@UI.FieldGroup#StatusGroup'
        }
    ],

    UI.FieldGroup #LeaveDetails : {
        Label : 'Leave Details',
        Data  : [
            { Label : 'Leave Type',      Value : leaveType },
            { Label : 'Start Date',      Value : startDate },
            { Label : 'End Date',        Value : endDate },
            { Label : 'Reason for Leave',Value : reason }
        ]
    },

    UI.FieldGroup #StatusGroup : {
        Label : 'Status Information',
        Data  : [
            { Label : 'Status',        Value : status },
            { Label : 'Created On',    Value : createdAt },
            { Label : 'Last Modified', Value : modifiedAt }
        ]
    }
);

// ── Status is read-only for employees ─────────────────────────────
annotate EmployeeService.LeaveRequests:status with @Core.Computed;
