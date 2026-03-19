sap.ui.define(['sap/fe/test/ListReport'], function(ListReport) {
    'use strict';

    var CustomPageDefinitions = {
        actions: {},
        assertions: {}
    };

    return new ListReport(
        {
            appId: 'com.sap.cap.leavemanagement.manager.managerui',
            componentId: 'LeaveRequestsList',
            contextPath: '/LeaveRequests'
        },
        CustomPageDefinitions
    );
});