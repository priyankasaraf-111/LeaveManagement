namespace my.leave;

using { cuid, managed } from '@sap/cds/common';

type LeaveStatus : String enum {
    PENDING;
    APPROVED;
    REJECTED;
}

type LeaveType : String enum {
    ANNUAL     = 'Annual Leave';
    SICK       = 'Sick Leave';
    MATERNITY  = 'Maternity Leave';
    PATERNITY  = 'Paternity Leave';
    UNPAID     = 'Unpaid Leave';
    EMERGENCY  = 'Emergency Leave';
}

// Value help entity for leaveType dropdown
entity LeaveTypes {
    key code : LeaveType;
        name : String(50);
}

entity Employees : cuid, managed {

    name        : String(100);
    email       : String(100);
    department  : String(100);

    manager     : Association to Employees;

    leaves      : Composition of many LeaveRequests
                  on leaves.employee = $self;
}

entity LeaveRequests : cuid, managed {

    employee    : Association to Employees;

    leaveType   : LeaveType;
    startDate   : Date;
    endDate     : Date;

    reason      : String(500);

    status      : LeaveStatus default 'PENDING';
}