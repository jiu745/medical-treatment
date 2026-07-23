import { sampleRows } from '../../utils/format.js';

export const metricOptions = ['本周', '本月', '本年'];

export const trendSets = {
  本周: {
    note: '点击节点查看当天金额',
    labels: ['周日', '周一', '周二', '周三', '周四', '周五', '周六'],
    values: [5.2, 6.4, 15.7, 7.3, 11.8, 7.6, 15.2]
  },
  本月: {
    note: '按周汇总中心报销',
    labels: ['第1周', '第2周', '第3周', '第4周', '第5周', '本周'],
    values: [18.6, 26.4, 22.1, 31.8, 28.5, 34.2]
  },
  本年: {
    note: '按季度汇总医疗费用',
    labels: ['一季度', '二季度', '三季度', '四季度'],
    values: [76.2, 93.5, 118.8, 104.6]
  }
};

export const week = [
  { week: '周日', date: 23 },
  { week: '周一', date: 24 },
  { week: '周二', date: 25 },
  { week: '周三', date: 26 },
  { week: '周四', date: 27 },
  { week: '周五', date: 28 },
  { week: '周六', date: 29 }
];

export function createAdminCards({ counts, yearTotalExpense, dashboardReminders, money }) {
  const catalogTotal = catalogCount(counts);
  return [
    {
      label: '本年医疗消费',
      value: money(yearTotalExpense),
      icon: 'Money',
      tone: 'blue',
      route: '/expense-query'
    },
    {
      label: '参保人员',
      value: Number(counts.people || 0).toLocaleString('zh-CN'),
      icon: 'UserFilled',
      tone: 'red',
      route: '/resources/people'
    },
    {
      label: '目录数据总量',
      value: Number(catalogTotal).toLocaleString('zh-CN'),
      icon: 'Download',
      tone: 'green',
      route: '/resources/drugs'
    },
    {
      label: '具体提醒',
      value: `${dashboardReminders.length} 条`,
      icon: 'ChatDotRound',
      tone: 'purple',
      route: '/dashboard'
    }
  ];
}

export function createStats(counts) {
  return [
    { label: '药品目录', value: counts.drugs || 0, hint: '已导入数据.xls' },
    { label: '诊疗项目', value: counts.diagnosisProjects || 0, hint: '支持编码检索' },
    { label: '待审批事项', value: counts.pendingApprovals || 0, hint: '资格与特检特治' },
    { label: '已结算单据', value: counts.settled || 0, hint: '可执行取消报销' }
  ];
}

export function createMiniStats(counts) {
  return [
    { label: '参保人员', value: counts.people || 0, icon: 'UserFilled', route: '/resources/people' },
    { label: '定点机构', value: counts.institutions || 0, icon: 'OfficeBuilding', route: '/resources/institutions' },
    { label: '服务设施', value: counts.serviceFacilities || 0, icon: 'Collection', route: '/resources/serviceFacilities' },
    { label: '病种目录', value: counts.diseases || 0, icon: 'Histogram', route: '/resources/diseases' }
  ];
}

export function createWorkflowActions(counts) {
  return [
    { label: '中心报销', value: '预结算', icon: 'CreditCard', route: '/reimbursement' },
    { label: '取消报销', value: counts.settled || 0, icon: 'RefreshLeft', route: '/cancel-reimbursement' },
    { label: '人员查询', value: counts.people || 0, icon: 'Search', route: '/expense-query' },
    { label: '批量维护', value: 'Excel', icon: 'UploadFilled', route: '/resources/benefitParams' }
  ];
}

export function createFlowSteps(counts, dashboardReminders) {
  const catalogTotal = catalogCount(counts);
  const people = Number(counts.people || 0);
  const settled = Number(counts.settled || 0);
  const pending = Number(counts.pendingApprovals || 0);
  return [
    {
      label: '人员核验',
      value: `${people.toLocaleString('zh-CN')}人`,
      icon: 'UserFilled',
      tone: 'blue',
      route: '/resources/people',
      percent: Math.min(100, 34 + people * 10)
    },
    {
      label: '目录匹配',
      value: `${catalogTotal.toLocaleString('zh-CN')}项`,
      icon: 'Collection',
      tone: 'green',
      route: '/resources/drugs',
      percent: Math.min(100, 28 + catalogTotal / 8)
    },
    {
      label: '审批提醒',
      value: `${dashboardReminders.length + pending}条`,
      icon: 'BellFilled',
      tone: pending ? 'orange' : 'purple',
      route: '/dashboard',
      percent: pending ? Math.min(100, 42 + pending * 14) : 76
    },
    {
      label: '结算归档',
      value: `${settled.toLocaleString('zh-CN')}单`,
      icon: 'CreditCard',
      tone: 'red',
      route: '/cancel-reimbursement',
      percent: Math.min(100, 40 + settled * 8)
    }
  ];
}

export function createQualityItems(counts) {
  return [
    {
      label: '目录基础数据',
      percent: Math.min(100, Math.round(catalogCount(counts) / 20)),
      status: 'success',
      route: '/resources/drugs'
    },
    {
      label: '待遇参数覆盖',
      percent: Math.min(100, Math.round((counts.dictionaryTypes || 0) + (counts.serviceFacilities || 0))),
      status: 'success',
      route: '/resources/benefitParams'
    },
    {
      label: '人员机构资料',
      percent: Math.min(100, Math.round(((counts.people || 0) + (counts.institutions || 0)) * 12)),
      status: 'success',
      route: '/resources/people'
    },
    {
      label: '待审批压力',
      percent: Math.max(0, Math.min(100, 100 - (counts.pendingApprovals || 0) * 12)),
      status: counts.pendingApprovals ? 'warning' : 'success',
      route: '/resources/specialApprovals'
    }
  ];
}

export function createSuggestions(activeDay) {
  return [
    {
      id: 'params',
      icon: 'FirstAidKit',
      title: activeDay === 27 ? '补齐待遇参数' : '复核起付标准',
      content: '住院结算需要完整起付线、分段比例和封顶线。',
      route: '/resources/benefitParams',
      primary: true
    },
    {
      id: 'approval',
      icon: 'DocumentChecked',
      title: '审批记录复核',
      content: '特殊项目需先审批，再进入预结算。',
      route: '/resources/specialApprovals'
    },
    {
      id: 'query',
      icon: 'Search',
      title: '查看人员费用',
      content: '核对年度费用累计与处方明细。',
      route: '/expense-query'
    }
  ];
}

export function buildDashboardReminders(data) {
  const notices = [];
  if (data.visitPending.total > 0) {
    notices.push({
      id: 'visit-pending',
      icon: 'OfficeBuilding',
      title: `就诊机构待审批 ${data.visitPending.total} 条`,
      content: '非默认定点机构就医需要先完成审批。',
      sample: `样例：${sampleRows(data.visitPending.items, ['approvalNo', 'personId', 'institutionCode'])}`,
      metric: `${data.visitPending.total}条`,
      type: 'warning',
      route: '/resources/visitApprovals',
      query: { keyword: '待审批' }
    });
  }
  if (data.specialPending.total > 0) {
    notices.push({
      id: 'special-pending',
      icon: 'DocumentChecked',
      title: `特检特治待审批 ${data.specialPending.total} 条`,
      content: '特殊药品或诊疗项目审批后才可进入报销校验。',
      sample: `样例：${sampleRows(data.specialPending.items, ['approvalNo', 'personId', 'itemCode'])}`,
      metric: `${data.specialPending.total}条`,
      type: 'warning',
      route: '/resources/specialApprovals',
      query: { keyword: '待审批' }
    });
  }

  const missingInstitution = data.people.items.filter((item) => !String(item.defaultInstitutionCode || '').trim());
  if (missingInstitution.length) {
    notices.push({
      id: 'people-missing-institution',
      icon: 'UserFilled',
      title: `人员定点机构缺失 ${missingInstitution.length} 条`,
      content: '缺少默认定点机构会影响报销校验和审批判断。',
      sample: `样例：${sampleRows(missingInstitution, ['personId', 'name', 'companyName'])}`,
      metric: `${missingInstitution.length}人`,
      type: 'danger',
      route: '/resources/people'
    });
  }

  notices.push({
    id: 'benefit-params',
    icon: 'FirstAidKit',
    title: `待遇参数 ${data.benefitParams.total} 组`,
    content: '用于起付线、封顶线和分段比例计算。',
    sample: `样例：${sampleRows(data.benefitParams.items, ['id', 'medicalType', 'personnelCategory', 'hospitalLevel'])}`,
    metric: `${data.benefitParams.total}组`,
    type: data.benefitParams.total < 6 ? 'warning' : 'primary',
    route: '/resources/benefitParams'
  });

  notices.push({
    id: 'settled',
    icon: 'CreditCard',
    title: `可取消报销 ${data.settled.total} 单`,
    content: '已结算记录可生成负记录并回滚年度累计。',
    sample: `最近：${sampleRows(data.settled.items, ['settlementNo', 'personName', 'institutionName'])}`,
    metric: `${data.settled.total}单`,
    type: 'success',
    route: '/cancel-reimbursement'
  });

  return notices;
}

function catalogCount(counts) {
  return (counts.drugs || 0) + (counts.diagnosisProjects || 0) + (counts.serviceFacilities || 0);
}
