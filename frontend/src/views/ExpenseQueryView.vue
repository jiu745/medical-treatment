<template>
  <div>
    <div class="toolbar-card surface">
      <div>
        <h1 class="page-title">医疗人员费用查询</h1>
        <p class="page-subtitle">查询个人年度累计、已结算就诊信息和处方明细。</p>
      </div>
      <div class="toolbar-actions">
        <el-input v-model="keyword" placeholder="个人ID / 姓名" clearable @keyup.enter="searchPerson">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" :icon="Search" @click="searchPerson">查询</el-button>
      </div>
    </div>

    <div class="query-grid">
      <section class="surface content-card">
        <h2>人员与年度累计</h2>
        <el-empty v-if="!person" description="请输入人员信息查询" />
        <div v-else class="person-summary">
          <div><span>姓名</span><strong>{{ person.name }}</strong></div>
          <div><span>个人ID</span><strong>{{ person.personId }}</strong></div>
          <div><span>单位</span><strong>{{ person.companyName }}</strong></div>
          <div><span>年度累计报销次数</span><strong>{{ annual.reimbursementCount || 0 }}</strong></div>
          <div><span>年度医疗费用累计</span><strong>{{ money(annual.totalExpense) }}</strong></div>
          <div><span>医保中心报销累计</span><strong>{{ money(annual.reimburseAmount) }}</strong></div>
          <div><span>个人自费累计</span><strong>{{ money(annual.selfPayAmount) }}</strong></div>
        </div>
      </section>

      <section class="surface content-card">
        <h2>病人就诊资料</h2>
        <el-table :data="reimbursements" height="420" @row-dblclick="openDetail">
          <el-table-column prop="settlementNo" label="结算单号" width="150" />
          <el-table-column prop="institutionName" label="医院" min-width="170" />
          <el-table-column prop="medicalType" label="医疗类别" width="100" />
          <el-table-column prop="settlementDate" label="结算日期" width="120" />
          <el-table-column prop="reimburseAmount" label="报销金额" width="120">
            <template #default="{ row }">{{ money(row.reimburseAmount) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">明细</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>

    <el-drawer v-model="detailVisible" title="处方明细" size="680px">
      <div class="detail-actions">
        <el-button :icon="Printer" @click="printDetail">打印费用详细</el-button>
      </div>
      <el-descriptions v-if="current" :column="2" border>
        <el-descriptions-item label="结算单号">{{ current.settlementNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ current.status }}</el-descriptions-item>
        <el-descriptions-item label="费用总额">{{ money(current.totalAmount) }}</el-descriptions-item>
        <el-descriptions-item label="中心报销">{{ money(current.reimburseAmount) }}</el-descriptions-item>
      </el-descriptions>
      <el-table :data="current?.details || []" class="detail-table">
        <el-table-column prop="itemCode" label="编码" width="150" />
        <el-table-column prop="itemName" label="项目" min-width="160" />
        <el-table-column prop="amount" label="金额" width="110">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="说明" min-width="220" />
      </el-table>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';
import { ElMessage } from 'element-plus';
import { Printer, Search } from '@element-plus/icons-vue';
import { api } from '../api/index.js';

const route = useRoute();
const keyword = ref(route.query.keyword || 'P10001');
const person = ref(null);
const annual = ref({});
const reimbursements = ref([]);
const detailVisible = ref(false);
const current = ref(null);

function money(value) {
  return Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

async function searchPerson() {
  const result = await api.searchPeople({ keyword: keyword.value });
  if (!result.items.length) {
    ElMessage.warning('未找到人员');
    return;
  }
  person.value = result.items[0];
  const expense = await api.personExpenses(person.value.personId);
  annual.value = expense.annual || {};
  reimbursements.value = expense.reimbursements;
}

function openDetail(row) {
  current.value = row;
  detailVisible.value = true;
}

function printDetail() {
  if (!current.value) return;
  ElMessage.success('已打开浏览器打印窗口，可打印费用详细');
  window.print();
}

onMounted(searchPerson);
</script>

<style scoped>
.toolbar-actions {
  display: flex;
  gap: 10px;
}

.toolbar-actions .el-input {
  width: 260px;
}

.query-grid {
  display: grid;
  grid-template-columns: 380px minmax(0, 1fr);
  gap: 22px;
}

.content-card h2 {
  margin: 0 0 18px;
  font-size: 19px;
}

.person-summary {
  display: grid;
  gap: 12px;
}

.person-summary div {
  padding: 14px;
  border-radius: 14px;
  background: #f8faff;
}

.person-summary span,
.person-summary strong {
  display: block;
}

.person-summary span {
  color: var(--muted);
  font-size: 13px;
}

.person-summary strong {
  margin-top: 8px;
  color: var(--purple);
}

.detail-table {
  margin-top: 18px;
}

.detail-actions {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 14px;
}

@media (max-width: 1120px) {
  .query-grid {
    grid-template-columns: 1fr;
  }
}
</style>
