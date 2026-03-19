using { my.leave } from '../db/schema';

// ── Employee Service (with draft: Create / Edit / Delete / Save) ──
service EmployeeService {

    @readonly
    entity Employees
        as projection on leave.Employees;

    @odata.draft.enabled
    entity LeaveRequests
        as projection on leave.LeaveRequests;

    @readonly
    entity LeaveTypes as projection on leave.LeaveTypes;
}

annotate EmployeeService.LeaveRequests with {
    leaveType @Common.ValueListWithFixedValues: true
              @Common.ValueList: {
                  $Type          : 'Common.ValueListType',
                  CollectionPath : 'LeaveTypes',
                  Parameters     : [
                      {
                          $Type             : 'Common.ValueListParameterOut',
                          LocalDataProperty : leaveType,
                          ValueListProperty : 'code'
                      }
                  ]
              };
}
annotate EmployeeService.LeaveRequests with {
    employee @UI.Hidden;
};
// ── Manager Service (no draft: Approve / Reject only) ─────────────
service ManagerService {

    @readonly
    entity Employees
        as projection on leave.Employees;

    entity LeaveRequests
        as projection on leave.LeaveRequests
        actions {
            @Common.IsActionCritical
            action approve();

            @Common.IsActionCritical
            action rejectLeave();
        };

    @readonly
    entity LeaveTypes as projection on leave.LeaveTypes;
}

annotate ManagerService.LeaveRequests with {
    leaveType @Common.ValueListWithFixedValues: true
              @Common.ValueList: {
                  $Type          : 'Common.ValueListType',
                  CollectionPath : 'LeaveTypes',
                  Parameters     : [
                      {
                          $Type             : 'Common.ValueListParameterOut',
                          LocalDataProperty : leaveType,
                          ValueListProperty : 'code'
                      }
                  ]
              };
}
