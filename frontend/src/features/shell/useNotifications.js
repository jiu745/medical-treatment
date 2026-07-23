import { computed, ref } from 'vue';
import { api } from '../../api/index.js';
import { formatDateTime, sampleRows } from '../../utils/format.js';

const READ_NOTICE_KEY = 'mic_read_notice_ids';

export function useNotifications({ auth, routeTo }) {
  const notificationVisible = ref(false);
  const notifications = ref([]);
  const notificationsLoading = ref(false);
  const notificationUpdatedAt = ref('');
  const readNoticeIds = ref(new Set(readStoredNoticeIds()));

  const unreadCount = computed(() => notifications.value.filter((item) => !item.read).length);
  const urgentNoticeCount = computed(() => notifications.value.filter((item) => ['danger', 'warning'].includes(item.type)).length);
  const notificationTitle = computed(() => `具体提醒 ${notifications.value.length} 条`);
  const notificationSummary = computed(() => (
    urgentNoticeCount.value
      ? `其中 ${urgentNoticeCount.value} 条需要优先处理`
      : '当前没有高优先级异常'
  ));

  function openNotifications() {
    notificationVisible.value = true;
    loadNotifications();
  }

  function handleNotice(notice) {
    notice.read = true;
    readNoticeIds.value.add(notice.id);
    localStorage.setItem(READ_NOTICE_KEY, JSON.stringify([...readNoticeIds.value]));
    notificationVisible.value = false;
    routeTo(notice.route, notice.query);
  }

  async function loadNotifications() {
    if (!auth.token) return;
    notificationsLoading.value = true;
    try {
      const sources = await fetchNotificationSources();
      notifications.value = buildNotifications(sources, readNoticeIds.value);
      notificationUpdatedAt.value = formatDateTime(new Date());
    } finally {
      notificationsLoading.value = false;
    }
  }

  return {
    notificationVisible,
    notifications,
    notificationsLoading,
    notificationUpdatedAt,
    unreadCount,
    notificationTitle,
    notificationSummary,
    openNotifications,
    handleNotice,
    loadNotifications
  };
}

export async function fetchNotificationSources() {
  const [
    dashboard,
    visitPending,
    specialPending,
    benefitParams,
    people,
    settled,
    drugs,
    diagnosis,
    services
  ] = await Promise.all([
    api.dashboard(),
    api.listResource('visitApprovals', { keyword: '待审批', page: 1, pageSize: 5 }),
    api.listResource('specialApprovals', { keyword: '待审批', page: 1, pageSize: 5 }),
    api.listResource('benefitParams', { page: 1, pageSize: 8 }),
    api.listResource('people', { page: 1, pageSize: 200 }),
    api.reimbursements({ keyword: '已结算', page: 1, pageSize: 5 }),
    api.listResource('drugs', { page: 1, pageSize: 5 }),
    api.listResource('diagnosisProjects', { page: 1, pageSize: 5 }),
    api.listResource('serviceFacilities', { page: 1, pageSize: 5 })
  ]);

  return {
    dashboard,
    visitPending,
    specialPending,
    benefitParams,
    people,
    settled,
    drugs,
    diagnosis,
    services
  };
}

export function buildNotifications(sources, readNoticeIds = new Set()) {
  const next = [];
  const {
    dashboard,
    visitPending,
    specialPending,
    benefitParams,
    people,
    settled,
    drugs,
    diagnosis,
    services
  } = sources;

  if (visitPending.total > 0) {
    next.push(withReadState({
      id: noticeId('visit-pending', visitPending.total, visitPending.items),
      icon: 'OfficeBuilding',
      title: `就诊机构待审批 ${visitPending.total} 条`,
      content: '未审批的非默认定点机构会影响中心报销校验。',
      sample: `样例：${sampleRows(visitPending.items, ['approvalNo', 'personId', 'institutionCode'])}`,
      metric: `${visitPending.total}条`,
      action: '处理',
      type: 'warning',
      route: '/resources/visitApprovals',
      query: { keyword: '待审批' }
    }, readNoticeIds));
  }

  if (specialPending.total > 0) {
    next.push(withReadState({
      id: noticeId('special-pending', specialPending.total, specialPending.items),
      icon: 'DocumentChecked',
      title: `特检特治待审批 ${specialPending.total} 条`,
      content: '特殊药品或诊疗项目审批后，预结算才能纳入可报销校验。',
      sample: `样例：${sampleRows(specialPending.items, ['approvalNo', 'personId', 'itemCode'])}`,
      metric: `${specialPending.total}条`,
      action: '审批',
      type: 'warning',
      route: '/resources/specialApprovals',
      query: { keyword: '待审批' }
    }, readNoticeIds));
  }

  const missingInstitution = people.items.filter((item) => !String(item.defaultInstitutionCode || '').trim());
  if (missingInstitution.length > 0) {
    next.push(withReadState({
      id: noticeId('people-missing-institution', missingInstitution.length, missingInstitution),
      icon: 'UserFilled',
      title: `人员定点机构缺失 ${missingInstitution.length} 条`,
      content: '缺少默认定点机构时，报销需要额外审批依据。',
      sample: `样例：${sampleRows(missingInstitution, ['personId', 'name', 'companyName'])}`,
      metric: `${missingInstitution.length}人`,
      action: '补全',
      type: 'danger',
      route: '/resources/people'
    }, readNoticeIds));
  }

  next.push(withReadState({
    id: noticeId('benefit-params', benefitParams.total, benefitParams.items),
    icon: 'FirstAidKit',
    title: `待遇参数已配置 ${benefitParams.total} 条`,
    content: '当前参数用于起付线、封顶线和分段报销比例计算。',
    sample: `样例：${sampleRows(benefitParams.items, ['id', 'medicalType', 'personnelCategory', 'hospitalLevel'])}`,
    metric: `${benefitParams.total}组`,
    action: '复核',
    type: benefitParams.total < 6 ? 'warning' : 'primary',
    route: '/resources/benefitParams'
  }, readNoticeIds));

  next.push(withReadState({
    id: noticeId('settled-reimbursements', settled.total, settled.items),
    icon: 'CreditCard',
    title: `可取消报销记录 ${settled.total} 条`,
    content: '已结算单据可进入取消报销，系统会生成负记录并回滚年度累计。',
    sample: `最近：${sampleRows(settled.items, ['settlementNo', 'personName', 'institutionName'])}`,
    metric: `${settled.total}单`,
    action: '查看',
    type: 'success',
    route: '/cancel-reimbursement'
  }, readNoticeIds));

  const catalogTotal = (dashboard.counts?.drugs || 0) + (dashboard.counts?.diagnosisProjects || 0) + (dashboard.counts?.serviceFacilities || 0);
  next.push(withReadState({
    id: `catalog-total-${catalogTotal}`,
    icon: 'Collection',
    title: `目录数据合计 ${catalogTotal} 条`,
    content: `药品 ${dashboard.counts?.drugs || 0} 条，诊疗项目 ${dashboard.counts?.diagnosisProjects || 0} 条，服务设施 ${dashboard.counts?.serviceFacilities || 0} 条。`,
    sample: `样例：${sampleRows([...drugs.items, ...diagnosis.items, ...services.items], ['code', 'name'])}`,
    metric: `${catalogTotal}条`,
    action: '维护',
    type: 'info',
    route: '/resources/drugs'
  }, readNoticeIds));

  return next;
}

function withReadState(notice, readNoticeIds) {
  return {
    ...notice,
    read: readNoticeIds.has(notice.id)
  };
}

function noticeId(prefix, total, rows = []) {
  const sample = rows.slice(0, 3).map((item) => (
    item.approvalNo || item.settlementNo || item.id || item.personId || item.code || ''
  )).filter(Boolean).join('-');
  return `${prefix}-${total}-${sample}`;
}

function readStoredNoticeIds() {
  try {
    const parsed = JSON.parse(localStorage.getItem(READ_NOTICE_KEY) || '[]');
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    localStorage.removeItem(READ_NOTICE_KEY);
    return [];
  }
}
