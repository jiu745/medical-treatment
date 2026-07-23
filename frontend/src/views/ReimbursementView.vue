<template>
  <div class="reimbursement">
    <div class="toolbar-card surface">
      <div>
        <h1 class="page-title">中心报销</h1>
        <p class="page-subtitle">按规约执行人员资格、病种、定点机构、特检特治和待遇参数校验。</p>
      </div>
      <div class="person-search">
        <el-input v-model="personKeyword" placeholder="输入个人ID或姓名" clearable @keyup.enter="searchPerson">
          <template #prefix><el-icon><UserFilled /></el-icon></template>
        </el-input>
        <el-button :icon="CreditCard" @click="readCard">模拟读卡</el-button>
        <el-button type="primary" :icon="Search" @click="searchPerson">查询人员</el-button>
      </div>
    </div>

    <div class="work-grid">
      <section class="surface content-card">
        <div class="section-head">
          <h2>人员信息</h2>
          <el-tag v-if="selectedPerson" type="success">已选择</el-tag>
        </div>
        <el-empty v-if="!selectedPerson" description="先查询并选择参保人员" />
        <div v-else class="person-card">
          <div>
            <span>姓名</span>
            <strong>{{ selectedPerson.name }}</strong>
          </div>
          <div>
            <span>个人ID</span>
            <strong>{{ selectedPerson.personId }}</strong>
          </div>
          <div>
            <span>人员类别</span>
            <strong>{{ selectedPerson.personnelCategory }}</strong>
          </div>
          <div>
            <span>单位</span>
            <strong>{{ selectedPerson.companyName }}</strong>
          </div>
          <div>
            <span>本年累计报销</span>
            <strong>{{ money(selectedPerson.yearReimburseAmount) }}</strong>
          </div>
          <div>
            <span>默认定点机构</span>
            <strong>{{ selectedPerson.defaultInstitutionCode }}</strong>
          </div>
        </div>
      </section>

      <section class="surface content-card">
        <div class="section-head">
          <h2>就诊信息</h2>
          <el-tag type="primary" effect="plain">住院号 / 门诊号</el-tag>
        </div>
        <el-form :model="admission" label-width="118px" class="admission-form">
          <el-form-item label="医疗类别">
            <el-select v-model="admission.medicalType">
              <el-option label="普通门诊" value="普通门诊" />
              <el-option label="门诊慢病" value="门诊慢病" />
              <el-option label="住院" value="住院" />
              <el-option label="异地就医" value="异地就医" />
            </el-select>
          </el-form-item>
          <el-form-item label="定点机构">
            <el-select v-model="admission.institutionCode" filterable>
              <el-option v-for="item in institutions" :key="item.code" :label="`${item.name}(${item.hospitalLevel})`" :value="item.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="病种">
            <el-select v-model="admission.diseaseCode" filterable>
              <el-option v-for="item in diseases" :key="item.code" :label="`${item.name}(${item.reimbursableFlag})`" :value="item.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="住院/门诊号">
            <el-input v-model="admission.visitNo" />
          </el-form-item>
          <el-form-item label="入院日期">
            <el-date-picker v-model="admission.admissionDate" value-format="YYYY-MM-DD" type="date" />
          </el-form-item>
          <el-form-item label="出院日期">
            <el-date-picker v-model="admission.dischargeDate" value-format="YYYY-MM-DD" type="date" />
          </el-form-item>
          <el-form-item label="出院原因">
            <el-select v-model="admission.dischargeReason">
              <el-option v-for="item in dischargeReasons" :key="item.value" :label="item.label" :value="item.label" />
            </el-select>
          </el-form-item>
        </el-form>
      </section>
    </div>

    <section class="surface content-card claim-check-card">
      <div class="section-head">
        <div>
          <h2>报销校验流程</h2>
          <p>对应功能结构 3.1：登记、处方、定点资格、审批、异地、在院、病种和待遇计算。</p>
        </div>
        <el-tag :type="settlementResult ? 'success' : 'info'" effect="light">
          {{ settlementResult ? '已完成预结算' : '待预结算' }}
        </el-tag>
      </div>
      <div class="claim-checks">
        <div v-for="step in checkSteps" :key="step.label" :class="['claim-check', step.state]">
          <span>{{ step.index }}</span>
          <strong>{{ step.label }}</strong>
          <small>{{ step.note }}</small>
          <el-tag :type="step.type" effect="light">{{ step.status }}</el-tag>
        </div>
      </div>
    </section>

    <section class="surface content-card">
      <div class="section-head">
        <div>
          <h2>处方明细</h2>
          <p>目录选择项目进入可报销规则；直接录入视为目录外自费项目。</p>
        </div>
        <div class="action-row">
          <el-button :icon="Plus" @click="openCatalog">从目录选择</el-button>
          <el-button :icon="EditPen" @click="addManual">直接录入</el-button>
        </div>
      </div>
      <el-table :data="prescriptions" class="prescription-table">
        <el-table-column prop="categoryLabel" label="收费项目类别" width="130" />
        <el-table-column prop="itemCode" label="项目编码" width="170" />
        <el-table-column prop="itemName" label="项目名称" min-width="180">
          <template #default="{ row }">
            <el-input v-if="row.manual" v-model="row.itemName" placeholder="目录外项目名称" />
            <span v-else>{{ row.itemName }}</span>
          </template>
        </el-table-column>
        <el-table-column label="单价" width="150">
          <template #default="{ row }">
            <el-input-number v-model="row.unitPrice" :min="0" :precision="2" />
          </template>
        </el-table-column>
        <el-table-column label="数量" width="140">
          <template #default="{ row }">
            <el-input-number v-model="row.quantity" :min="1" :precision="0" />
          </template>
        </el-table-column>
        <el-table-column label="金额" width="120">
          <template #default="{ row }">{{ money(row.unitPrice * row.quantity) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ $index }">
            <el-button link type="danger" @click="prescriptions.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="settlement-actions">
        <el-button :icon="Refresh" @click="resetClaim">重置</el-button>
        <el-button type="primary" :loading="calculating" @click="preSettle">预结算</el-button>
        <el-button type="success" :disabled="!settlementResult" :loading="settling" @click="settle">报销结算</el-button>
        <el-button :icon="Printer" :disabled="!settlementResult" @click="printSettlement">打印结算单</el-button>
      </div>
    </section>

    <section v-if="settlementResult" class="surface content-card result-card">
      <div class="section-head">
        <h2>预结算结果</h2>
        <el-button :icon="Printer" @click="printSettlement">打印结算单据</el-button>
      </div>
      <div class="result-grid">
        <div v-for="item in resultItems" :key="item.label">
          <span>{{ item.label }}</span>
          <strong>{{ money(item.value) }}</strong>
        </div>
      </div>
      <el-table :data="settlementResult.details" height="260">
        <el-table-column prop="itemName" label="项目名称" min-width="180" />
        <el-table-column prop="amount" label="金额" width="110">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column prop="coveredAmount" label="可报销部分" width="120">
          <template #default="{ row }">{{ money(row.coveredAmount) }}</template>
        </el-table-column>
        <el-table-column prop="selfPayAmount" label="自费部分" width="120">
          <template #default="{ row }">{{ money(row.selfPayAmount) }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="计算说明" min-width="260" />
      </el-table>
    </section>

    <el-dialog v-model="catalogVisible" title="选择目录项目" width="760px">
      <div class="catalog-toolbar">
        <el-segmented v-model="catalogCategory" :options="catalogOptions" />
        <el-input v-model="catalogKeyword" placeholder="编码 / 名称" clearable @keyup.enter="loadCatalog" />
        <el-button :icon="Search" @click="loadCatalog">查询</el-button>
      </div>
      <el-table v-loading="catalogLoading" :data="catalogRows" height="360" @row-dblclick="selectCatalog">
        <el-table-column prop="code" label="编码" width="170" />
        <el-table-column prop="name" label="名称" min-width="180" />
        <el-table-column prop="chargeCategory" label="收费类别" width="110" />
        <el-table-column prop="chargeLevel" label="等级" width="90" />
        <el-table-column prop="validFlag" label="有效" width="90" />
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="primary" @click="selectCatalog(row)">选择</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog v-model="personDialog" title="选择参保人员" width="720px">
      <el-table :data="personRows" height="320" @row-dblclick="selectPerson">
        <el-table-column prop="personId" label="个人ID" width="120" />
        <el-table-column prop="name" label="姓名" width="100" />
        <el-table-column prop="companyName" label="单位" min-width="180" />
        <el-table-column prop="personnelCategory" label="人员类别" width="120" />
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="primary" @click="selectPerson(row)">选择</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { CreditCard, EditPen, Plus, Printer, Refresh, Search } from '@element-plus/icons-vue';
import { api } from '../api/index.js';

const personKeyword = ref('P10001');
const selectedPerson = ref(null);
const personDialog = ref(false);
const personRows = ref([]);
const institutions = ref([]);
const diseases = ref([]);
const dischargeReasons = ref([]);
const prescriptions = ref([]);
const settlementResult = ref(null);
const calculating = ref(false);
const settling = ref(false);
const catalogVisible = ref(false);
const catalogLoading = ref(false);
const catalogKeyword = ref('');
const catalogCategory = ref('drug');
const catalogRows = ref([]);
const catalogOptions = [
  { label: '药品', value: 'drug' },
  { label: '诊疗项目', value: 'diagnosis' },
  { label: '服务设施', value: 'service' }
];

const admission = reactive({
  medicalType: '住院',
  institutionCode: '',
  diseaseCode: '',
  visitNo: `ZY${Date.now().toString().slice(-6)}`,
  admissionDate: '2026-07-10',
  dischargeDate: '2026-07-18',
  dischargeReason: '正常治愈出院'
});

const resultItems = computed(() => {
  const r = settlementResult.value || {};
  return [
    { label: '费用总额', value: r.totalAmount },
    { label: '目录可报销', value: r.catalogCoveredAmount },
    { label: '起付标准', value: r.deductible },
    { label: '分段自费', value: r.segmentSelfPayAmount },
    { label: '封顶线自费', value: r.capSelfPayAmount },
    { label: '个人自费', value: r.selfPayAmount },
    { label: '中心报销金额', value: r.reimburseAmount },
    { label: '年度累计报销', value: r.yearReimburseAfter }
  ];
});

const checkSteps = computed(() => {
  const hasPerson = Boolean(selectedPerson.value);
  const hasAdmission = Boolean(admission.medicalType && admission.institutionCode && admission.diseaseCode && admission.admissionDate);
  const hasPrescriptions = prescriptions.value.length > 0;
  const settled = Boolean(settlementResult.value);
  return [
    checkStep(1, '人员及账户信息', hasPerson, hasPerson ? `${selectedPerson.value.name} / ${selectedPerson.value.personId}` : '读卡或录入个人编号查询'),
    checkStep(2, '门诊挂号/住院登记', hasAdmission, hasAdmission ? `${admission.medicalType} / ${admission.visitNo}` : '填写医疗类别、定点机构、诊断和日期'),
    checkStep(3, '处方明细保存', hasPrescriptions, hasPrescriptions ? `已录入 ${prescriptions.value.length} 条处方` : '从目录选择或直接录入处方'),
    checkStep(4, '定点资格校验', settled, settled ? '已由后端完成校验' : '预结算时校验人员默认定点和审批'),
    checkStep(5, '审批信息校验', settled, settled ? '特检特治审批已参与计算' : '特殊项目需有有效审批'),
    checkStep(6, '异地/在院/病种校验', settled, settled ? '登记和病种信息已通过校验' : '预结算时校验异地、在院状态和病种'),
    checkStep(7, '待遇计算并显示结果', settled, settled ? `中心报销 ${money(settlementResult.value.reimburseAmount)}` : '点击预结算生成结果')
  ];
});

function checkStep(index, label, passed, note) {
  return {
    index,
    label,
    note,
    state: passed ? 'passed' : 'waiting',
    status: passed ? '通过' : '待处理',
    type: passed ? 'success' : 'info'
  };
}

function money(value) {
  return Number(value || 0).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  });
}

async function searchPerson() {
  const data = await api.searchPeople({ keyword: personKeyword.value });
  personRows.value = data.items;
  if (data.items.length === 1) selectPerson(data.items[0]);
  else personDialog.value = true;
}

async function readCard() {
  personKeyword.value = selectedPerson.value?.personId || personKeyword.value || 'P10001';
  await searchPerson();
  ElMessage.success('已读取本地演示社保卡信息');
}

function selectPerson(row) {
  selectedPerson.value = row;
  if (row.defaultInstitutionCode) admission.institutionCode = row.defaultInstitutionCode;
  personDialog.value = false;
}

async function loadBasics() {
  const [institutionData, diseaseData, reasons] = await Promise.all([
    api.listResource('institutions', { page: 1, pageSize: 100 }),
    api.listResource('diseases', { page: 1, pageSize: 100 }),
    api.dictionary('出院原因')
  ]);
  institutions.value = institutionData.items;
  diseases.value = diseaseData.items;
  dischargeReasons.value = reasons;
  admission.institutionCode = institutions.value.find((item) => item.code === 'H001')?.code || institutions.value[0]?.code || '';
  admission.diseaseCode = diseases.value[0]?.code || '';
  admission.dischargeReason = reasons[0]?.label || admission.dischargeReason;
}

async function openCatalog() {
  catalogVisible.value = true;
  await loadCatalog();
}

async function loadCatalog() {
  catalogLoading.value = true;
  try {
    const data = await api.searchCatalog({
      category: catalogCategory.value,
      keyword: catalogKeyword.value,
      pageSize: 30
    });
    catalogRows.value = data.items;
  } finally {
    catalogLoading.value = false;
  }
}

function selectCatalog(row) {
  const categoryLabel = catalogOptions.find((item) => item.value === catalogCategory.value)?.label || '项目';
  prescriptions.value.push({
    category: catalogCategory.value,
    categoryLabel,
    itemCode: row.code,
    itemName: row.name,
    unitPrice: Number(row.maxLimit || 0) > 0 ? Number(row.maxLimit) : 25,
    quantity: 1,
    manual: false
  });
  catalogVisible.value = false;
}

function addManual() {
  prescriptions.value.push({
    category: 'manual',
    categoryLabel: '目录外',
    itemCode: '',
    itemName: '',
    unitPrice: 50,
    quantity: 1,
    manual: true
  });
}

function buildPayload() {
  if (!selectedPerson.value) throw new Error('请先选择参保人员');
  if (!admission.institutionCode || !admission.diseaseCode) throw new Error('请完整填写就诊信息');
  if (!prescriptions.value.length) throw new Error('请录入处方明细');
  return {
    personId: selectedPerson.value.personId,
    admission: { ...admission },
    prescriptions: prescriptions.value.map((item) => ({
      ...item,
      amount: Number(item.unitPrice || 0) * Number(item.quantity || 0)
    }))
  };
}

async function preSettle() {
  try {
    calculating.value = true;
    settlementResult.value = await api.preSettle(buildPayload());
    ElMessage.success('预结算完成');
  } catch (error) {
    if (error.message && !error.response) ElMessage.error(error.message);
  } finally {
    calculating.value = false;
  }
}

async function settle() {
  try {
    settling.value = true;
    const data = await api.settle(buildPayload());
    settlementResult.value = data.result;
    selectedPerson.value = data.person;
    ElMessage.success(`结算成功：${data.reimbursement.settlementNo}`);
  } finally {
    settling.value = false;
  }
}

function printSettlement() {
  if (!settlementResult.value) return;
  ElMessage.success('已打开浏览器打印窗口，可打印结算单据');
  window.print();
}

function resetClaim() {
  prescriptions.value = [];
  settlementResult.value = null;
  admission.visitNo = `ZY${Date.now().toString().slice(-6)}`;
}

watch([catalogCategory, catalogKeyword], () => {
  if (catalogVisible.value) loadCatalog();
});

onMounted(async () => {
  await loadBasics();
  await searchPerson();
});
</script>

<style scoped>
.reimbursement {
  display: grid;
  gap: 22px;
}

.person-search,
.action-row,
.catalog-toolbar,
.settlement-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.person-search .el-input {
  width: 260px;
}

.work-grid {
  display: grid;
  grid-template-columns: 0.9fr 1.1fr;
  gap: 22px;
}

.section-head {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: center;
  margin-bottom: 16px;
}

.section-head h2 {
  margin: 0;
  font-size: 19px;
}

.section-head p {
  margin: 6px 0 0;
  color: var(--muted);
}

.person-card {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.person-card div,
.result-grid div {
  padding: 14px;
  border-radius: 14px;
  background: #f8faff;
}

.person-card span,
.result-grid span {
  display: block;
  color: var(--muted);
  font-size: 13px;
}

.person-card strong,
.result-grid strong {
  display: block;
  margin-top: 8px;
  color: var(--purple);
  font-size: 17px;
}

.admission-form {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  column-gap: 8px;
}

.prescription-table {
  margin-top: 12px;
}

.claim-check-card {
  padding-bottom: 18px;
}

.claim-checks {
  display: grid;
  grid-template-columns: repeat(7, minmax(120px, 1fr));
  gap: 10px;
}

.claim-check {
  position: relative;
  display: grid;
  min-height: 126px;
  align-content: start;
  gap: 7px;
  padding: 14px;
  overflow: hidden;
  border: 1px solid #e7edf7;
  border-radius: 16px;
  background: #f8faff;
}

.claim-check::after {
  position: absolute;
  right: -24px;
  bottom: -24px;
  width: 70px;
  height: 70px;
  content: "";
  border-radius: 50%;
  background: rgba(84, 184, 242, 0.12);
}

.claim-check.passed {
  border-color: rgba(25, 191, 117, 0.32);
  background: linear-gradient(180deg, rgba(247, 255, 251, 0.98), rgba(255, 255, 255, 0.92));
}

.claim-check > span {
  display: grid;
  width: 26px;
  height: 26px;
  place-items: center;
  border-radius: 10px;
  background: var(--brand);
  color: #fff;
  font-weight: 800;
}

.claim-check strong {
  font-size: 14px;
}

.claim-check small {
  min-height: 36px;
  color: var(--muted);
  line-height: 1.5;
}

.settlement-actions {
  justify-content: flex-end;
  margin-top: 18px;
}

.result-card h2 {
  margin: 0 0 18px;
}

.result-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 18px;
}

.catalog-toolbar {
  margin-bottom: 12px;
}

.catalog-toolbar .el-input {
  width: 260px;
}

@media (max-width: 1180px) {
  .work-grid,
  .admission-form,
  .result-grid,
  .claim-checks {
    grid-template-columns: 1fr;
  }
}

@media print {
  .medical-sidebar,
  .topbar,
  .toolbar-card,
  .claim-check-card,
  .settlement-actions,
  .catalog-toolbar,
  .assist-dock {
    display: none !important;
  }
}
</style>
