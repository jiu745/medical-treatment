import { createRouter, createWebHistory } from 'vue-router';
import { getToken } from '../utils/token.js';

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true }
  },
  {
    path: '/',
    component: () => import('../layout/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('../views/DashboardView.vue'),
        meta: { title: '首页' }
      },
      {
        path: 'resources/:resource',
        name: 'resource-list',
        component: () => import('../views/ResourceListView.vue'),
        meta: { title: '基础维护' }
      },
      {
        path: 'reimbursement',
        name: 'reimbursement',
        component: () => import('../views/ReimbursementView.vue'),
        meta: { title: '中心报销' }
      },
      {
        path: 'cancel-reimbursement',
        name: 'cancel-reimbursement',
        component: () => import('../views/CancelReimbursementView.vue'),
        meta: { title: '取消报销' }
      },
      {
        path: 'expense-query',
        name: 'expense-query',
        component: () => import('../views/ExpenseQueryView.vue'),
        meta: { title: '医疗人员费用查询' }
      },
      {
        path: 'ai-assistant',
        name: 'ai-assistant',
        component: () => import('../views/AiAssistantView.vue'),
        meta: { title: '医保AI问答' }
      },
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/dashboard'
  }
];

const router = createRouter({
  history: createWebHistory(),
  routes
});

router.beforeEach((to) => {
  const token = getToken();
  if (!to.meta.public && !token) {
    return {
      path: '/login',
      query: { redirect: to.fullPath }
    };
  }
  if (to.path === '/login' && token) return '/dashboard';
  return true;
});

router.afterEach((to) => {
  document.title = `${to.meta.title || '医保中心'} - 医保中心报销系统`;
});

export default router;
