const chargeCategoryOptions = ['西药', '中成药', '中草药', '诊疗费', '服务设施'];
const chargeLevelOptions = ['甲类', '乙类', '丙类'];
const hospitalLevelOptions = ['全部医院', '社区医院', '三级医院', '二级医院', '一级医院'];
const yesNoOptions = [
  { label: '否', value: '否' },
  { label: '是', value: '是' }
];
const approvalOptions = [
  { label: '不需要审批', value: '否' },
  { label: '需要审批', value: '是' }
];
const maintainWorkflow = ['录入查询条件', '系统显示检索结果', '新增/修改/删除信息', '保存维护结果'];

export const resourceConfigs = {
  drugs: {
    title: '药品信息维护',
    description: '来源于数据.xls 药品目录，支持项目编号、名称、等级和有效期查询。',
    idKey: 'code',
    formColumns: 2,
    formWidth: '960px',
    keywordPlaceholder: '药品编码 / 药品名称',
    workflow: ['录入药品编码或名称查询', '系统显示药品目录信息', '新增/修改/删除药品信息', '保存药品目录信息'],
    fields: [
      { prop: 'code', label: '药品编码', required: true, readonlyOnEdit: true, width: 180 },
      { prop: 'name', label: '药品名称', required: true, width: 190 },
      { prop: 'chargeCategory', label: '收费类别', type: 'select', options: chargeCategoryOptions, defaultValue: '西药', width: 110 },
      { prop: 'chargeLevel', label: '收费项目等级', aliases: ['项目等级'], type: 'select', options: chargeLevelOptions, defaultValue: '乙类', width: 120 },
      { prop: 'unit', label: '药品剂量单位', aliases: ['药品计量单位', '剂量单位'], width: 120 },
      { prop: 'maxLimit', label: '最高限价', type: 'number', width: 110 },
      { prop: 'needApproval', label: '是否需要审批标志', aliases: ['需审批'], type: 'radio', options: approvalOptions, defaultValue: '否', width: 150 },
      { prop: 'hospitalLevel', label: '医院等级', type: 'select', options: hospitalLevelOptions, defaultValue: '全部医院', width: 120 },
      { prop: 'spec', label: '规格', width: 150 },
      { prop: 'tradeName', label: '药品商品名', aliases: ['商品名'], width: 150 },
      { prop: 'startDate', label: '开始日期', type: 'date', width: 120 },
      { prop: 'endDate', label: '终止日期', type: 'date', width: 120 },
      { prop: 'validFlag', label: '有效标识', aliases: ['有效标志'], type: 'radio', options: ['无效', '有效'], defaultValue: '有效', width: 100 },
      { prop: 'specialFlag', label: '特检特制标志', aliases: ['特检特治标志'], type: 'radio', options: yesNoOptions, defaultValue: '否', width: 120 }
    ]
  },
  diagnosisProjects: {
    title: '诊疗项目信息维护',
    description: '维护诊疗项目目录，中心报销时按甲乙丙类和医院等级校验。',
    idKey: 'code',
    keywordPlaceholder: '项目编码 / 项目名称',
    workflow: ['录入诊疗项目查询条件', '系统检索诊疗项目信息', '新增/修改/删除诊疗项目', '保存诊疗项目信息'],
    fields: [
      { prop: 'code', label: '项目编码', required: true, width: 160 },
      { prop: 'name', label: '项目名称', required: true, width: 220 },
      { prop: 'chargeCategory', label: '收费类别', width: 120 },
      { prop: 'chargeLevel', label: '项目等级', type: 'select', options: ['甲类', '乙类', '丙类'], width: 100 },
      { prop: 'maxLimit', label: '最高限价', type: 'number', width: 110 },
      { prop: 'needApproval', label: '需审批', type: 'select', options: ['是', '否'], width: 90 },
      { prop: 'hospitalLevel', label: '医院等级', type: 'select', options: ['全部医院', '社区医院', '三级医院', '二级医院', '一级医院'], width: 110 },
      { prop: 'validFlag', label: '有效标志', type: 'select', options: ['有效', '无效'], width: 100 }
    ]
  },
  serviceFacilities: {
    title: '服务设施项目维护',
    description: '服务设施按规则全额纳入可报销费用。',
    idKey: 'code',
    keywordPlaceholder: '设施编码 / 设施名称',
    workflow: ['录入服务设施编码或条件', '系统查询服务设施信息', '新增/修改/删除服务设施', '保存服务设施项目信息'],
    fields: [
      { prop: 'code', label: '设施编码', required: true, width: 140 },
      { prop: 'name', label: '服务设施名称', required: true, width: 220 },
      { prop: 'chargeCategory', label: '收费类别', width: 130 },
      { prop: 'validFlag', label: '有效标志', type: 'select', options: ['有效', '无效'], width: 100 }
    ]
  },
  diseases: {
    title: '病种信息维护',
    description: '维护病种目录和是否允许中心报销。',
    idKey: 'code',
    keywordPlaceholder: '疾病编码 / 病种名称',
    workflow: ['录入病种查询条件', '系统显示病种目录', '新增/修改/删除病种信息', '保存病种维护结果'],
    fields: [
      { prop: 'code', label: '疾病编码', required: true, width: 130 },
      { prop: 'name', label: '病种名称', required: true, width: 170 },
      { prop: 'diseaseType', label: '疾病种类', width: 150 },
      { prop: 'reimbursableFlag', label: '报销标志', type: 'select', options: ['可报销', '不可报销'], width: 110 },
      { prop: 'remark', label: '备注', width: 220 }
    ]
  },
  institutions: {
    title: '定点医疗机构信息维护',
    description: '维护医保定点机构，供就诊审批和中心报销校验。',
    idKey: 'code',
    keywordPlaceholder: '机构编号 / 机构名称',
    workflow: ['录入机构查询条件', '系统显示定点机构结果', '维护定点医疗机构信息', '保存机构维护结果'],
    fields: [
      { prop: 'code', label: '机构编号', required: true, width: 130 },
      { prop: 'name', label: '机构名称', required: true, width: 190 },
      { prop: 'hospitalLevel', label: '医院等级', type: 'select', options: ['一级医院', '二级医院', '三级医院', '社区医院'], width: 110 },
      { prop: 'category', label: '机构类别', width: 120 },
      { prop: 'representative', label: '法人代表', width: 110 },
      { prop: 'contactName', label: '联系人', width: 100 },
      { prop: 'phone', label: '联系电话', width: 130 },
      { prop: 'address', label: '地址', width: 220 },
      { prop: 'remark', label: '备注', width: 180 }
    ]
  },
  benefitParams: {
    title: '医疗待遇计算参数维护',
    description: '维护起付标准、封顶线和分段报销比例。',
    idKey: 'id',
    keywordPlaceholder: '医疗类别 / 人员类别 / 医院等级',
    workflow: ['选择参数类别', '查询待遇计算参数', '录入起付/封顶/比例', '保存待遇参数'],
    fields: [
      { prop: 'medicalType', label: '医疗类别', required: true, type: 'select', options: ['普通门诊', '门诊慢病', '住院', '异地就医'], width: 120 },
      { prop: 'personnelCategory', label: '医疗人员类别', required: true, type: 'select', options: ['在职职工', '退休人员', '居民', '公务员'], width: 130 },
      { prop: 'hospitalLevel', label: '医院等级', required: true, type: 'select', options: ['一级医院', '二级医院', '三级医院', '社区医院'], width: 110 },
      { prop: 'deductible', label: '起付标准', type: 'number', width: 110 },
      { prop: 'capLine', label: '封顶线', type: 'number', width: 110 },
      { prop: 'segmentsText', label: '分段比例', width: 260 }
    ]
  },
  visitApprovals: {
    title: '人员就诊机构审批',
    description: '审批参保人员到非固定定点医疗机构就医的资格。',
    idKey: 'approvalNo',
    keywordPlaceholder: '审批编号 / 人员ID / 机构编码',
    workflow: ['输入个人编号', '系统显示人员和单位概要', '查询就诊机构审批信息', '新增/维护/删除审批信息', '保存审批结果'],
    fields: [
      { prop: 'approvalNo', label: '审批编号', required: true, width: 140 },
      { prop: 'personId', label: '人员ID', required: true, width: 120 },
      { prop: 'approvalType', label: '审批类别', width: 120 },
      { prop: 'institutionCode', label: '定点机构编码', required: true, width: 140 },
      { prop: 'startDate', label: '开始日期', type: 'date', width: 120 },
      { prop: 'endDate', label: '终止日期', type: 'date', width: 120 },
      { prop: 'opinion', label: '审批意见', width: 200 },
      { prop: 'approver', label: '审批人', width: 100 },
      { prop: 'approvalDate', label: '审批日期', type: 'date', width: 120 },
      { prop: 'status', label: '审批标志', type: 'select', options: ['已审批', '待审批', '驳回'], width: 100 }
    ]
  },
  specialApprovals: {
    title: '特检特治审批',
    description: '审批特殊药品或诊疗项目，供中心报销时校验。',
    idKey: 'approvalNo',
    keywordPlaceholder: '审批编号 / 人员ID / 项目编码',
    workflow: ['输入查询条件', '系统显示特检特治审批信息', '录入/修改/删除审批信息', '保存特检特治审批结果'],
    fields: [
      { prop: 'approvalNo', label: '审批编号', required: true, width: 140 },
      { prop: 'personId', label: '人员ID', required: true, width: 120 },
      { prop: 'approvalType', label: '审批类别', width: 120 },
      { prop: 'itemCode', label: '药品/项目编码', required: true, width: 150 },
      { prop: 'startDate', label: '开始日期', type: 'date', width: 120 },
      { prop: 'endDate', label: '终止日期', type: 'date', width: 120 },
      { prop: 'opinion', label: '审批意见', width: 200 },
      { prop: 'approver', label: '审批人', width: 100 },
      { prop: 'approvalDate', label: '审批日期', type: 'date', width: 120 },
      { prop: 'status', label: '审批标志', type: 'select', options: ['已审批', '待审批', '驳回'], width: 100 }
    ]
  },
  companies: {
    title: '单位基本信息维护',
    description: '维护参保单位基本信息。',
    idKey: 'code',
    keywordPlaceholder: '单位编号 / 单位名称',
    workflow: maintainWorkflow,
    fields: [
      { prop: 'code', label: '单位编号', required: true, width: 130 },
      { prop: 'name', label: '单位名称', required: true, width: 180 },
      { prop: 'type', label: '单位类型', type: 'select', options: ['机关', '企业', '事业', '学校', '一般单位'], width: 120 },
      { prop: 'address', label: '地址', width: 220 },
      { prop: 'postcode', label: '邮编', width: 100 },
      { prop: 'phone', label: '联系电话', width: 130 }
    ]
  },
  people: {
    title: '个人基本信息维护',
    description: '维护参保人员、医保类别和默认定点机构。',
    idKey: 'personId',
    keywordPlaceholder: '个人ID / 姓名 / 证件编号',
    workflow: ['录入个人查询条件', '系统显示个人和单位信息', '新增/修改/删除个人信息', '保存个人基本信息'],
    fields: [
      { prop: 'personId', label: '个人ID', required: true, width: 120 },
      { prop: 'name', label: '姓名', required: true, width: 100 },
      { prop: 'gender', label: '性别', type: 'select', options: ['男', '女'], width: 80 },
      { prop: 'idType', label: '证件类型', width: 100 },
      { prop: 'idNo', label: '证件编号', width: 180 },
      { prop: 'birthDate', label: '出生日期', type: 'date', width: 120 },
      { prop: 'companyCode', label: '单位编码', width: 120 },
      { prop: 'companyName', label: '单位名称', width: 170 },
      { prop: 'personnelCategory', label: '医疗人员类别', type: 'select', options: ['在职职工', '退休人员', '居民', '公务员'], width: 130 },
      { prop: 'healthStatus', label: '健康状况', width: 110 },
      { prop: 'medicalCardNo', label: '社保卡号', width: 150 },
      { prop: 'defaultInstitutionCode', label: '定点机构编码', width: 130 }
    ]
  }
};

export const menuGroups = [
  { title: '首页', icon: 'HomeFilled', route: '/dashboard' },
  {
    title: '医疗基本信息维护',
    icon: 'FirstAidKit',
    children: [
      { title: '药品信息维护', route: '/resources/drugs' },
      { title: '诊疗项目信息维护', route: '/resources/diagnosisProjects' },
      { title: '服务设施项目维护', route: '/resources/serviceFacilities' },
      { title: '病种信息维护', route: '/resources/diseases' },
      { title: '定点医疗机构信息维护', route: '/resources/institutions' },
      { title: '医疗待遇计算参数维护', route: '/resources/benefitParams' }
    ]
  },
  {
    title: '医疗待遇审批',
    icon: 'Checked',
    children: [
      { title: '人员就诊机构审批', route: '/resources/visitApprovals' },
      { title: '特检特治审批', route: '/resources/specialApprovals' }
    ]
  },
  {
    title: '医保中心报销',
    icon: 'CreditCard',
    children: [
      { title: '中心报销', route: '/reimbursement' },
      { title: '取消报销', route: '/cancel-reimbursement' }
    ]
  },
  { title: '综合查询', icon: 'Search', route: '/expense-query' },
  { title: '医保AI问答', icon: 'ChatDotRound', route: '/ai-assistant' },
  {
    title: '公共业务',
    icon: 'OfficeBuilding',
    children: [
      { title: '单位基本信息维护', route: '/resources/companies' },
      { title: '个人基本信息维护', route: '/resources/people' }
    ]
  }
];
