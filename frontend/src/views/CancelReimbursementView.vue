<template>
  <div>
    <div class="toolbar-card surface">
      <div>
        <h1 class="page-title">取消报销</h1>
        <p class="page-subtitle">对已结算记录执行反操作，生成负记录并恢复个人年度累计。</p>
      </div>
      <div class="toolbar-actions">
        <el-input v-model="keyword" placeholder="结算单号 / 人员姓名 / 个人ID" clearable @keyup.enter="load">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" :icon="Refresh" @click="load">查询</el-button>
      </div>
    </div>

    <div class="surface content-card">
      <div class="cancel-flow">
        <div>
          <strong>取消规则</strong>
          <span>查询结算记录 → 选择可取消记录 → 填写取消原因 → 系统回滚年度累计并插入负记录</span>
        </div>
        <el-tag type="warning" effect="light">默认允许 {{ cancelLimitDays }} 天内取消</el-tag>
      </div>
      <el-table v-loading="loading" :data="rows" height="calc(100vh - 250px)">
        <el-table-column prop="settlementNo" label="结算单号" width="150" />
        <el-table-column prop="personName" label="姓名" width="100" />
        <el-table-column prop="institutionName" label="就诊医院" min-width="180" />
        <el-table-column prop="settlementDate" label="结算日期" width="120" />
        <el-table-column prop="totalAmount" label="费用总额" width="120">
          <template #default="{ row }">{{ money(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column prop="reimburseAmount" label="中心报销" width="120">
          <template #default="{ row }">{{ money(row.reimburseAmount) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === '已取消' ? 'info' : 'success'">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="取消条件" width="130">
          <template #default="{ row }">
            <el-tag :type="canCancel(row) ? 'success' : 'info'" effect="light">
              {{ cancelState(row) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="danger" :disabled="!canCancel(row)" @click="openCancel(row)">取消报销</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="cancelVisible" title="取消报销确认" width="520px">
      <el-descriptions v-if="cancelTarget" :column="1" border>
        <el-descriptions-item label="结算单号">{{ cancelTarget.settlementNo }}</el-descriptions-item>
        <el-descriptions-item label="人员">{{ cancelTarget.personName }} / {{ cancelTarget.personId }}</el-descriptions-item>
        <el-descriptions-item label="中心报销">{{ money(cancelTarget.reimburseAmount) }}</el-descriptions-item>
        <el-descriptions-item label="条件">{{ cancelState(cancelTarget) }}</el-descriptions-item>
      </el-descriptions>
      <el-input
        v-model="cancelReason"
        class="cancel-reason"
        type="textarea"
        :rows="4"
        maxlength="120"
        show-word-limit
        placeholder="请输入取消原因，例如：处方录入错误，需恢复原信息后重新结算"
      />
      <template #footer>
        <el-button @click="cancelVisible = false">返回</el-button>
        <el-button type="danger" :loading="canceling" @click="confirmCancel">确认取消并生成负记录</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { ElMessage } from 'element-plus';
import { Refresh } from '@element-plus/icons-vue';
import { api } from '../api/index.js';

const cancelLimitDays = 30;
const keyword = ref('');
const loading = ref(false);
const canceling = ref(false);
const cancelVisible = ref(false);
const cancelTarget = ref(null);
const cancelReason = ref('');
const rows = ref([]);
const today = computed(() => new Date());

function money(value) {
  return Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

async function load() {
  loading.value = true;
  try {
    const data = await api.reimbursements({ keyword: keyword.value, pageSize: 100 });
    rows.value = data.items;
  } finally {
    loading.value = false;
  }
}

function daysSince(dateValue) {
  if (!dateValue) return 0;
  const date = new Date(`${String(dateValue).slice(0, 10)}T00:00:00`);
  if (Number.isNaN(date.getTime())) return 0;
  return Math.floor((today.value.getTime() - date.getTime()) / 86400000);
}

function canCancel(row) {
  return row.status === '已结算' && daysSince(row.settlementDate) <= cancelLimitDays;
}

function cancelState(row) {
  if (row.status !== '已结算') return row.status || '不可取消';
  const days = daysSince(row.settlementDate);
  if (days > cancelLimitDays) return `超过${cancelLimitDays}天`;
  return `可取消，剩余${Math.max(0, cancelLimitDays - days)}天`;
}

function openCancel(row) {
  cancelTarget.value = row;
  cancelReason.value = '';
  cancelVisible.value = true;
}

async function confirmCancel() {
  if (!cancelReason.value.trim()) {
    ElMessage.warning('请填写取消原因');
    return;
  }
  canceling.value = true;
  try {
    await api.cancelReimbursement(cancelTarget.value.id, { reason: cancelReason.value.trim() });
    ElMessage.success('已取消报销、回滚年度累计并生成负记录');
    cancelVisible.value = false;
    await load();
  } finally {
    canceling.value = false;
  }
}

onMounted(load);
</script>

<style scoped>
.toolbar-actions {
  display: flex;
  gap: 10px;
}

.toolbar-actions .el-input {
  width: 300px;
}

.cancel-flow {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
  padding: 12px 14px;
  border: 1px solid #e7edf7;
  border-radius: 16px;
  background: #f8faff;
}

.cancel-flow div {
  display: grid;
  gap: 5px;
}

.cancel-flow span {
  color: var(--muted);
  font-size: 13px;
}

.cancel-reason {
  margin-top: 14px;
}
</style>
