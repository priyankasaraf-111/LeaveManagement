sap.ui.define([
    "sap/fe/test/JourneyRunner",
	"com/sap/cap/leavemanagement/manager/managerui/test/integration/pages/LeaveRequestsList",
	"com/sap/cap/leavemanagement/manager/managerui/test/integration/pages/LeaveRequestsObjectPage"
], function (JourneyRunner, LeaveRequestsList, LeaveRequestsObjectPage) {
    'use strict';

    var runner = new JourneyRunner({
        launchUrl: sap.ui.require.toUrl('com/sap/cap/leavemanagement/manager/managerui') + '/test/flp.html#app-preview',
        pages: {
			onTheLeaveRequestsList: LeaveRequestsList,
			onTheLeaveRequestsObjectPage: LeaveRequestsObjectPage
        },
        async: true
    });

    return runner;
});

