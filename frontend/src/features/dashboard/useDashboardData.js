import { ref } from 'vue';
import { api } from '../../api/index.js';
import { buildDashboardReminders } from './dashboardModel.js';

export function useDashboardData() {
  const reminderLoading = ref(false);
  const dashboardReminders = ref([]);
  const dashboard = ref({
    counts: {},
    recentReimbursements: [],
    yearTotalExpense: 0,
    yearReimburseAmount: 0
  });

  async function loadDashboard() {
    reminderLoading.value = true;
    try {
      const [
        dashboardData,
        visitPending,
        specialPending,
        benefitParams,
        people,
        settled
      ] = await Promise.all([
        api.dashboard(),
        api.listResource('visitApprovals', { keyword: '待审批', page: 1, pageSize: 5 }),
        api.listResource('specialApprovals', { keyword: '待审批', page: 1, pageSize: 5 }),
        api.listResource('benefitParams', { page: 1, pageSize: 8 }),
        api.listResource('people', { page: 1, pageSize: 200 }),
        api.reimbursements({ keyword: '已结算', page: 1, pageSize: 5 })
      ]);
      dashboard.value = dashboardData;
      dashboardReminders.value = buildDashboardReminders({
        visitPending,
        specialPending,
        benefitParams,
        people,
        settled,
        counts: dashboardData.counts || {}
      });
    } finally {
      reminderLoading.value = false;
    }
  }

  return {
    dashboard,
    dashboardReminders,
    reminderLoading,
    loadDashboard
  };
}
