<template>
  <div class="dashboard">
    <section class="dashboard-left">
      <div class="admin-card-grid">
        <button
          v-for="(card, index) in adminCards"
          :key="card.label"
          :class="['admin-card', card.tone]"
          :style="{ '--enter-index': index }"
          type="button"
          @click="router.push(card.route)"
        >
          <span class="admin-card__icon"><el-icon><component :is="card.icon" /></el-icon></span>
          <span class="admin-card__value">{{ card.value }}</span>
          <span class="admin-card__label">{{ card.label }}</span>
        </button>
      </div>

      <div class="flow-ribbon" aria-label="医保办理流程">
        <button
          v-for="(step, index) in flowSteps"
          :key="step.label"
          :class="['flow-step', step.tone]"
          :style="{ '--step-index': index, '--step-progress': `${step.percent}%` }"
          type="button"
          @click="router.push(step.route)"
        >
          <span class="flow-step__node">
            <el-icon><component :is="step.icon" /></el-icon>
          </span>
          <span class="flow-step__text">
            <small>{{ step.label }}</small>
            <strong>{{ step.value }}</strong>
          </span>
          <span class="flow-step__meter"><i /></span>
        </button>
      </div>

      <div class="surface hero-card">
        <div class="hero-card__head">
          <div>
            <h1 class="page-title">医保中心工作台</h1>
            <p class="page-subtitle">目录维护、待遇审批、中心报销和综合查询集中办理。</p>
          </div>
          <div class="metric-tabs" role="group" aria-label="切换曲线周期">
            <button
              v-for="option in metricOptions"
              :key="option"
              type="button"
              :class="{ active: option === activeMetric }"
              @click="activeMetric = option"
            >
              {{ option }}
            </button>
          </div>
        </div>

        <div class="trend-summary">
          <div>
            <span>{{ activeMetric }}报销金额</span>
            <strong>{{ selectedTrend.label }}：{{ selectedTrend.value }} 万元</strong>
          </div>
          <el-tag type="success" effect="light">{{ trendConfig.note }}</el-tag>
        </div>

        <svg class="trend" viewBox="0 0 680 260" role="img" aria-label="报销趋势曲线图">
          <line v-for="line in 5" :key="line" x1="40" :y1="line * 40" x2="650" :y2="line * 40" />
          <polygon :points="trendArea" />
          <polyline :points="trendPolyline" />
          <g
            v-for="(point, index) in trendPoints"
            :key="point.label"
            class="trend-point"
            :class="{ active: index === selectedTrendIndex }"
            @click="selectedTrendIndex = index"
          >
            <line v-if="index === selectedTrendIndex" :x1="point.x" :y1="point.y" :x2="point.x" y2="214" class="focus-line" />
            <circle :cx="point.x" :cy="point.y" r="7" />
            <text v-if="index === selectedTrendIndex" :x="point.x - 24" :y="point.y - 16">{{ point.value }}万</text>
          </g>
          <text v-for="point in trendPoints" :key="`${point.label}-label`" :x="point.x - 16" y="244">{{ point.label }}</text>
        </svg>

        <div class="trend-node-list" aria-label="曲线数据节点">
          <button
            v-for="(point, index) in trendPoints"
            :key="`${point.label}-button`"
            type="button"
            :class="{ active: index === selectedTrendIndex }"
            @click="selectedTrendIndex = index"
          >
            <span>{{ point.label }}</span>
            <strong>{{ point.value }} 万</strong>
          </button>
        </div>
      </div>

      <div class="stat-grid">
        <div v-for="item in stats" :key="item.label" class="surface soft-stat ecg-module-card">
          <EcgBackdrop class="module-ecg module-ecg--small" variant="quiet" />
          <div class="soft-stat__label">{{ item.label }}</div>
          <div class="soft-stat__value">{{ item.value }}</div>
          <div class="soft-stat__hint">{{ item.hint }}</div>
        </div>
      </div>

      <div class="helper-strip">
        <button v-for="item in workflowActions" :key="item.label" type="button" @click="router.push(item.route)">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
          <strong>{{ item.value }}</strong>
        </button>
      </div>

      <div class="surface content-card reminder-board">
        <div class="section-head">
          <div>
            <h2>具体提醒</h2>
            <p>按当前后端数据生成，显示数量、样例和处理入口。</p>
          </div>
          <el-button :loading="reminderLoading" @click="loadDashboard">刷新提醒</el-button>
        </div>
        <div v-if="!dashboardReminders.length && !reminderLoading" class="empty-reminder">
          暂无需要优先处理的提醒
        </div>
        <div v-else class="reminder-list">
          <button
            v-for="notice in dashboardReminders"
            :key="notice.id"
            :class="['reminder-item', notice.type]"
            type="button"
            @click="router.push({ path: notice.route, query: notice.query || {} })"
          >
            <el-icon><component :is="notice.icon" /></el-icon>
            <span>
              <strong>{{ notice.title }}</strong>
              <small>{{ notice.content }}</small>
              <em>{{ notice.sample }}</em>
            </span>
            <b>{{ notice.metric }}</b>
          </button>
        </div>
      </div>

      <div class="surface content-card settlement-card">
        <div class="section-head">
          <div>
            <h2>最近结算</h2>
            <p>双击记录可在综合查询中查看处方明细。</p>
          </div>
          <el-button type="primary" plain @click="$router.push('/reimbursement')">办理报销</el-button>
        </div>
        <el-table :data="dashboard.recentReimbursements" height="280" @row-dblclick="goExpense">
          <el-table-column prop="settlementNo" label="结算单号" width="150" />
          <el-table-column prop="personName" label="姓名" width="100" />
          <el-table-column prop="institutionName" label="就诊医院" min-width="180" />
          <el-table-column prop="totalAmount" label="费用总额" width="120">
            <template #default="{ row }">{{ money(row.totalAmount) }}</template>
          </el-table-column>
          <el-table-column prop="reimburseAmount" label="中心报销" width="120">
            <template #default="{ row }">{{ money(row.reimburseAmount) }}</template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === '已结算' ? 'success' : 'info'">{{ row.status }}</el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>

    <aside class="dashboard-right">
      <div class="profile-card">
        <span class="profile-avatar">{{ userInitial }}</span>
        <strong>{{ auth.user?.name || '张三丰' }}</strong>
      </div>

      <div class="health-metrics">
        <button v-for="item in miniStats" :key="item.label" class="mini-card" type="button" @click="router.push(item.route)">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
          <strong>{{ item.value }}</strong>
        </button>
      </div>

      <div class="surface content-card calendar-card">
        <div class="section-head compact">
          <h2>诊断建议</h2>
          <el-tag type="primary" effect="plain">7月 {{ activeDay }}日</el-tag>
        </div>
        <div class="week-row">
          <button
            v-for="day in week"
            :key="day.date"
            type="button"
            :class="['day-box', { active: day.date === activeDay }]"
            @click="activeDay = day.date"
          >
            <span>{{ day.week }}</span>
            <strong>{{ day.date }}</strong>
          </button>
        </div>
        <button
          v-for="suggestion in suggestions"
          :key="suggestion.id"
          :class="['suggestion', { primary: suggestion.primary }]"
          type="button"
          @click="goSuggestion(suggestion)"
        >
          <el-icon><component :is="suggestion.icon" /></el-icon>
          <div>
            <strong>{{ suggestion.title }}</strong>
            <span>{{ suggestion.content }}</span>
          </div>
          <el-button circle :plain="!suggestion.primary"><el-icon><ArrowRight /></el-icon></el-button>
        </button>
      </div>

      <div class="surface content-card quality-card">
        <div class="section-head compact">
          <h2>数据辅助</h2>
          <el-tag effect="plain">自动检查</el-tag>
        </div>
        <button v-for="item in qualityItems" :key="item.label" type="button" @click="router.push(item.route)">
          <span>{{ item.label }}</span>
          <el-progress :percentage="item.percent" :status="item.status" />
        </button>
      </div>

      <div class="insurance-card">
        <span>本年度医疗消费</span>
        <strong>{{ money(dashboard.yearTotalExpense) }}</strong>
        <span>本年度医保实时报销</span>
        <strong class="green">{{ money(dashboard.yearReimburseAmount) }}</strong>
        <small>6 2 1 7 &nbsp;&nbsp; 8 8 8 8 &nbsp;&nbsp; 8 8 8 8 &nbsp;&nbsp; 8 8 8 8</small>
      </div>
    </aside>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import {
  createAdminCards,
  createFlowSteps,
  createMiniStats,
  createQualityItems,
  createStats,
  createSuggestions,
  createWorkflowActions,
  metricOptions,
  trendSets,
  week
} from '../features/dashboard/dashboardModel.js';
import { useDashboardData } from '../features/dashboard/useDashboardData.js';
import { useAuthStore } from '../stores/auth.js';
import { money } from '../utils/format.js';
import EcgBackdrop from '../components/EcgBackdrop.vue';

const router = useRouter();
const auth = useAuthStore();
const userInitial = computed(() => (auth.user?.name || '医保').slice(0, 1));
const activeMetric = ref('本周');
const activeDay = ref(27);
const selectedTrendIndex = ref(4);
const { dashboard, dashboardReminders, reminderLoading, loadDashboard } = useDashboardData();

const trendConfig = computed(() => trendSets[activeMetric.value]);
const trendPoints = computed(() => {
  const values = trendConfig.value.values;
  const labels = trendConfig.value.labels;
  const max = Math.max(...values, 1);
  const min = Math.min(...values, 0);
  const span = Math.max(max - min, 1);
  const step = labels.length > 1 ? 600 / (labels.length - 1) : 0;
  return labels.map((label, index) => ({
    label,
    value: values[index],
    x: 48 + step * index,
    y: 200 - ((values[index] - min) / span) * 132
  }));
});

const trendPolyline = computed(() => trendPoints.value.map((point) => `${point.x},${point.y}`).join(' '));
const trendArea = computed(() => {
  if (!trendPoints.value.length) return '';
  const firstPoint = trendPoints.value[0];
  const lastPoint = trendPoints.value[trendPoints.value.length - 1];
  return `${firstPoint.x},214 ${trendPolyline.value} ${lastPoint.x},214`;
});
const selectedTrend = computed(() => trendPoints.value[selectedTrendIndex.value] || trendPoints.value[0] || { label: '', value: 0 });
const counts = computed(() => dashboard.value.counts || {});
const adminCards = computed(() => createAdminCards({
  counts: counts.value,
  yearTotalExpense: dashboard.value.yearTotalExpense,
  dashboardReminders: dashboardReminders.value,
  money
}));
const stats = computed(() => createStats(counts.value));
const miniStats = computed(() => createMiniStats(counts.value));
const workflowActions = computed(() => createWorkflowActions(counts.value));
const qualityItems = computed(() => createQualityItems(counts.value));
const suggestions = computed(() => createSuggestions(activeDay.value));
const flowSteps = computed(() => createFlowSteps(counts.value, dashboardReminders.value));

watch(activeMetric, () => {
  selectedTrendIndex.value = Math.min(2, trendPoints.value.length - 1);
});

function goExpense(row) {
  router.push({ path: '/expense-query', query: { keyword: row.personId } });
}

function goSuggestion(suggestion) {
  router.push(suggestion.route);
}

onMounted(() => {
  loadDashboard();
  window.addEventListener('mic-refresh-page', loadDashboard);
});

onBeforeUnmount(() => {
  window.removeEventListener('mic-refresh-page', loadDashboard);
});
</script>

<style scoped>
.dashboard {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 420px;
  gap: 28px;
}

.dashboard-left {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 22px;
  min-width: 0;
}

.admin-card-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 18px;
}

.admin-card {
  position: relative;
  display: grid;
  min-height: 112px;
  grid-template-columns: 62px minmax(0, 1fr);
  grid-template-rows: 1fr auto;
  gap: 4px 14px;
  align-items: center;
  padding: 20px;
  overflow: hidden;
  border: 0;
  border-radius: 8px;
  color: #fff;
  text-align: right;
  cursor: pointer;
  box-shadow: 0 18px 34px rgba(47, 72, 120, 0.16);
  animation: responsive-card-in calc(var(--motion-duration, 340ms) + 120ms) ease both;
  animation-delay: calc(var(--enter-index, 0) * 55ms);
  transition: transform var(--motion-duration, 280ms) ease, box-shadow var(--motion-duration, 280ms) ease, filter var(--motion-duration, 280ms) ease;
}

.admin-card::after {
  position: absolute;
  right: -32px;
  bottom: -42px;
  width: 120px;
  height: 120px;
  content: "";
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.13);
  transition: transform 0.36s ease;
}

.admin-card::before {
  position: absolute;
  inset: 0;
  content: "";
  background: linear-gradient(120deg, transparent 20%, rgba(255, 255, 255, 0.26) 44%, transparent 68%);
  opacity: 0;
  transform: translateX(-70%);
}

.admin-card:hover {
  transform: translateY(calc(var(--motion-depth, 1) * -4px)) scale(1.012);
  filter: saturate(1.08);
  box-shadow: 0 22px 42px rgba(47, 72, 120, 0.2);
}

.admin-card:hover::before {
  opacity: 1;
  animation: shine-sweep 0.72s ease both;
}

.admin-card:hover::after {
  transform: scale(1.12) translate(-4px, -4px);
}

.admin-card.blue {
  background: #1688f2;
}

.admin-card.red {
  background: #f43f3a;
}

.admin-card.green {
  background: #19bf75;
}

.admin-card.purple {
  background: #8a66dc;
}

.admin-card__icon {
  z-index: 1;
  display: grid;
  width: 48px;
  height: 48px;
  grid-row: span 2;
  place-items: center;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.22);
  font-size: 24px;
}

.admin-card__value,
.admin-card__label {
  z-index: 1;
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.admin-card__value {
  align-self: end;
  font-size: 26px;
  font-weight: 900;
}

.admin-card__label {
  align-self: start;
  opacity: 0.92;
  font-size: 13px;
  font-weight: 700;
}

.flow-ribbon {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.flow-step {
  --step-color: var(--brand);
  position: relative;
  display: grid;
  min-height: 92px;
  grid-template-columns: 46px minmax(0, 1fr);
  gap: 12px;
  align-items: center;
  overflow: hidden;
  padding: 16px;
  border: 1px solid #e2e8f4;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.88);
  color: var(--ink);
  text-align: left;
  cursor: pointer;
  animation: responsive-flow-in calc(var(--motion-duration, 340ms) + 160ms) ease both;
  animation-delay: calc(var(--step-index, 0) * 70ms);
  box-shadow: 0 14px 30px rgba(47, 72, 120, 0.07);
  transition: transform 0.22s ease, border-color 0.22s ease, box-shadow 0.22s ease;
}

.flow-step::before {
  position: absolute;
  inset: 0;
  content: "";
  background: linear-gradient(120deg, transparent, color-mix(in srgb, var(--step-color) 16%, transparent), transparent);
  opacity: 0;
  transform: translateX(-80%);
}

.flow-step::after {
  position: absolute;
  inset: auto 16px 13px 74px;
  height: 3px;
  content: "";
  border-radius: 999px;
  background: linear-gradient(90deg, var(--step-color), transparent);
  opacity: 0.42;
  transform-origin: left center;
  animation: meter-breathe 2.8s ease-in-out infinite;
}

.flow-step:hover {
  transform: translateY(calc(var(--motion-depth, 1) * -3px));
  border-color: color-mix(in srgb, var(--step-color) 48%, #e2e8f4);
  box-shadow: 0 20px 38px rgba(47, 72, 120, 0.12);
}

.flow-step:hover::before {
  opacity: 1;
  animation: flow-light-sweep 0.72s ease both;
}

.flow-step.blue {
  --step-color: #1688f2;
}

.flow-step.green {
  --step-color: #19bf75;
}

.flow-step.orange {
  --step-color: #f2a52b;
}

.flow-step.purple {
  --step-color: #8a66dc;
}

.flow-step.red {
  --step-color: #f43f3a;
}

.flow-step__node {
  display: grid;
  width: 46px;
  height: 46px;
  place-items: center;
  border-radius: 16px;
  background: color-mix(in srgb, var(--step-color) 14%, #fff);
  color: var(--step-color);
  font-size: 22px;
}

.flow-step__text small,
.flow-step__text strong {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.flow-step__text small {
  color: var(--muted);
  font-size: 12px;
}

.flow-step__text strong {
  margin-top: 5px;
  color: var(--purple);
  font-size: 18px;
}

.flow-step__meter {
  position: absolute;
  right: 16px;
  bottom: 13px;
  left: 74px;
  height: 3px;
  overflow: hidden;
  border-radius: 999px;
  background: #edf2f9;
}

.flow-step__meter i {
  display: block;
  width: var(--step-progress);
  height: 100%;
  border-radius: inherit;
  background: var(--step-color);
  transition: width 0.35s ease;
}

.soft-stat .module-ecg {
  --ecg-top: 8px;
  --ecg-right: 8px;
}

.hero-card {
  padding: 28px;
}

.hero-card__head,
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
}

.section-head h2 {
  margin: 0;
  font-size: 20px;
}

.section-head p {
  margin: 6px 0 0;
  color: var(--muted);
}

.metric-tabs {
  display: inline-flex;
  padding: 4px;
  border: 1px solid #e7ebf7;
  border-radius: 14px;
  background: #fff;
}

.metric-tabs button {
  min-width: 58px;
  height: 34px;
  border: 0;
  border-radius: 10px;
  background: transparent;
  color: #8d94aa;
  cursor: pointer;
}

.metric-tabs button.active,
.metric-tabs button:hover {
  background: var(--brand);
  color: #fff;
  box-shadow: 0 8px 18px rgba(84, 184, 242, 0.25);
}

.trend-summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-top: 20px;
  padding: 14px 18px;
  border-radius: 16px;
  background: #f8faff;
}

.trend-summary span,
.trend-summary strong {
  display: block;
}

.trend-summary span {
  color: var(--muted);
  font-size: 13px;
}

.trend-summary strong {
  margin-top: 6px;
  color: var(--purple);
  font-size: 20px;
}

.trend-summary :deep(.el-tag) {
  max-width: 100%;
  height: auto;
  min-height: 24px;
  white-space: normal;
}

.trend {
  width: 100%;
  height: 270px;
  margin-top: 8px;
}

.trend line {
  stroke: #e0e6f2;
  stroke-dasharray: 5 6;
}

.trend polyline {
  fill: none;
  stroke: var(--brand);
  stroke-dasharray: 760;
  stroke-linecap: round;
  stroke-linejoin: round;
  stroke-width: 4;
  animation: draw-trend calc(760ms + var(--motion-duration, 340ms)) ease both;
}

.trend polygon {
  fill: color-mix(in srgb, var(--brand) 15%, transparent);
  opacity: 0.8;
  animation: fade-rise 0.7s ease both;
}

.trend-point {
  cursor: pointer;
}

.trend-point circle {
  fill: #7dd24f;
  stroke: #fff;
  stroke-width: 5;
  transition: transform 0.18s ease;
  transform-box: fill-box;
  transform-origin: center;
}

.trend-point.active circle {
  animation: point-pulse 1.6s ease infinite;
}

.trend-point.active circle,
.trend-point:hover circle {
  fill: var(--brand-strong);
  transform: scale(1.35);
}

.trend .focus-line {
  stroke: rgba(84, 184, 242, 0.5);
  stroke-dasharray: 4 6;
}

.trend text {
  fill: #a1a9bd;
  font-size: 16px;
}

.trend-point.active text {
  fill: var(--purple);
  font-weight: 800;
}

.trend-node-list {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(92px, 1fr));
  gap: 10px;
  margin-top: 8px;
}

.trend-node-list button {
  display: grid;
  gap: 5px;
  padding: 10px;
  border: 1px solid #e4e9f4;
  border-radius: 14px;
  background: #fff;
  color: var(--ink);
  cursor: pointer;
}

.trend-node-list button:hover,
.trend-node-list button.active {
  border-color: rgba(84, 184, 242, 0.68);
  background: #f0f9ff;
}

.trend-node-list span {
  color: var(--muted);
  font-size: 12px;
}

.trend-node-list strong {
  color: var(--purple);
  font-size: 15px;
}

.helper-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.helper-strip button {
  display: flex;
  min-height: 74px;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border: 1px solid #e2e8f4;
  border-radius: 16px;
  background: #fff;
  color: var(--ink);
  text-align: left;
  cursor: pointer;
  box-shadow: 0 12px 26px rgba(47, 72, 120, 0.06);
  transition: transform var(--motion-duration, 280ms) ease, background var(--motion-duration, 280ms) ease, border-color var(--motion-duration, 280ms) ease;
}

.helper-strip button:hover {
  transform: translateY(calc(var(--motion-depth, 1) * -2px));
  border-color: rgba(84, 184, 242, 0.62);
  background: var(--brand-soft);
}

.helper-strip .el-icon {
  display: grid;
  width: 42px;
  height: 42px;
  place-items: center;
  flex: 0 0 auto;
  border-radius: 14px;
  background: var(--brand-soft);
  color: var(--brand-strong);
  font-size: 22px;
}

.helper-strip span,
.helper-strip strong {
  display: block;
}

.helper-strip span {
  color: var(--muted);
  font-size: 13px;
}

.helper-strip strong {
  margin-top: 4px;
  color: var(--purple);
  font-size: 17px;
}

.reminder-board {
  display: grid;
  gap: 14px;
}

.reminder-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.reminder-item {
  display: grid;
  min-height: 116px;
  grid-template-columns: 46px minmax(0, 1fr) auto;
  gap: 12px;
  align-items: center;
  padding: 14px;
  border: 1px solid #e6ebf5;
  border-radius: 8px;
  background: #fff;
  color: var(--ink);
  text-align: left;
  cursor: pointer;
  transition: transform 0.22s ease, background 0.22s ease, border-color 0.22s ease;
}

.reminder-item:hover {
  transform: translateX(calc(var(--motion-depth, 1) * 4px));
  border-color: rgba(84, 184, 242, 0.65);
  background: #f8fbff;
}

.reminder-item > .el-icon {
  display: grid;
  width: 46px;
  height: 46px;
  place-items: center;
  border-radius: 14px;
  background: #f0f7ff;
  color: var(--brand-strong);
  font-size: 23px;
}

.reminder-item.warning > .el-icon {
  background: #fff6e7;
  color: #d98806;
}

.reminder-item.danger > .el-icon {
  background: #fff1f2;
  color: #f04455;
}

.reminder-item.success > .el-icon {
  background: #eefaf1;
  color: #46a85c;
}

.reminder-item strong,
.reminder-item small,
.reminder-item em {
  display: block;
}

.reminder-item small {
  margin-top: 5px;
  color: var(--muted);
  line-height: 1.45;
}

.reminder-item em {
  margin-top: 7px;
  color: #66728b;
  font-size: 12px;
  font-style: normal;
}

.reminder-item b {
  min-width: 44px;
  color: var(--purple);
  text-align: right;
  font-size: 18px;
}

.empty-reminder {
  display: grid;
  min-height: 86px;
  place-items: center;
  border: 1px dashed #dce4f2;
  border-radius: 8px;
  color: var(--muted);
}

.dashboard-right {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  align-content: start;
  gap: 22px;
}

.profile-card {
  display: flex;
  align-items: center;
  gap: 14px;
}

.profile-avatar {
  display: grid;
  width: 58px;
  height: 58px;
  place-items: center;
  border-radius: 50%;
  background: var(--brand-soft, #ecf8ff);
  color: var(--brand-strong);
  font-size: 22px;
  font-weight: 900;
}

.profile-card strong {
  font-size: 18px;
}

.health-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.mini-card {
  display: grid;
  min-height: 132px;
  place-items: center;
  border: 1px solid #e2e6f7;
  border-radius: 18px;
  background: #fff;
  cursor: pointer;
  transition: transform 0.22s ease, box-shadow 0.22s ease, border-color 0.22s ease;
}

.mini-card:hover {
  transform: translateY(calc(var(--motion-depth, 1) * -3px));
  border-color: rgba(84, 184, 242, 0.55);
  box-shadow: 0 14px 30px rgba(47, 72, 120, 0.08);
}

.mini-card .el-icon {
  width: 46px;
  height: 46px;
  border: 1px solid #90dc69;
  border-radius: 14px;
  color: #75c84b;
  font-size: 24px;
}

.mini-card span {
  color: #a1a6c0;
  font-size: 12px;
}

.mini-card strong {
  color: var(--purple);
  font-size: 20px;
}

.compact h2 {
  margin: 0;
}

.week-row {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 8px;
  margin: 18px 0;
}

.day-box {
  display: grid;
  height: 70px;
  place-items: center;
  border: 0;
  border-radius: 16px;
  color: #5c5898;
  background: transparent;
  cursor: pointer;
  transition: transform 0.2s ease, color 0.2s ease, background 0.2s ease;
}

.day-box span {
  font-size: 12px;
}

.day-box strong {
  font-size: 18px;
}

.day-box.active,
.day-box:hover {
  transform: translateY(calc(var(--motion-depth, 1) * -2px));
  background: var(--brand);
  color: #fff;
}

.suggestion {
  display: grid;
  width: 100%;
  grid-template-columns: 58px minmax(0, 1fr) 48px;
  gap: 14px;
  align-items: center;
  margin-top: 12px;
  padding: 18px;
  border: 1px solid #dde3ef;
  border-radius: 18px;
  background: #fff;
  color: var(--ink);
  text-align: left;
  cursor: pointer;
  transition: transform 0.22s ease, box-shadow 0.22s ease, border-color 0.22s ease;
}

.suggestion:hover {
  transform: translateX(calc(var(--motion-depth, 1) * 3px));
  border-color: rgba(84, 184, 242, 0.65);
  box-shadow: 0 14px 30px rgba(47, 72, 120, 0.08);
}

.suggestion.primary {
  border-color: transparent;
  background: var(--brand);
  color: #fff;
}

.suggestion > .el-icon {
  font-size: 40px;
}

.suggestion strong,
.suggestion span {
  display: block;
}

.suggestion span {
  margin-top: 6px;
  color: inherit;
  opacity: 0.72;
  font-size: 13px;
}

.quality-card {
  display: grid;
  gap: 13px;
}

.quality-card button {
  display: grid;
  gap: 8px;
  padding: 10px 0;
  border: 0;
  border-bottom: 1px solid #edf1f7;
  background: transparent;
  color: var(--ink);
  text-align: left;
  cursor: pointer;
}

.quality-card button:last-child {
  border-bottom: 0;
}

.quality-card button:hover span {
  color: var(--brand-strong);
}

.quality-card span {
  font-weight: 800;
}

.insurance-card {
  display: grid;
  gap: 8px;
  padding: 28px;
  border: 1px solid #b7e0fb;
  border-radius: 20px;
  background:
    linear-gradient(135deg, rgba(235, 248, 255, 0.96), rgba(247, 252, 255, 0.96)),
    repeating-linear-gradient(90deg, rgba(84, 184, 242, 0.12) 0 1px, transparent 1px 18px);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.75), 0 20px 42px rgba(47, 72, 120, 0.08);
}

.insurance-card span {
  color: var(--ink);
  font-weight: 700;
}

.insurance-card strong {
  color: var(--brand);
  font-size: 26px;
}

.insurance-card .green {
  color: #7ccf52;
}

.insurance-card small {
  margin-top: 18px;
  color: #b6cce3;
  letter-spacing: 7px;
}

@media (max-width: 1280px) {
  .dashboard {
    grid-template-columns: 1fr;
  }

  .dashboard-right {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 1100px) {
  .admin-card-grid,
  .reminder-list,
  .flow-ribbon {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 760px) {
  .dashboard {
    gap: 18px;
  }

  .admin-card-grid,
  .helper-strip,
  .flow-ribbon,
  .health-metrics {
    grid-template-columns: 1fr;
  }

  .hero-card {
    padding: 18px;
  }

  .hero-card__head,
  .section-head {
    flex-wrap: wrap;
  }

  .metric-tabs {
    width: 100%;
  }

  .metric-tabs button {
    flex: 1;
    min-width: 0;
  }

  .reminder-list {
    grid-template-columns: 1fr;
  }

  .admin-card {
    min-height: 104px;
    padding: 16px;
  }

  .admin-card__value {
    font-size: 20px;
  }

  .flow-step {
    min-height: 84px;
  }

  .admin-card {
    animation-name: responsive-card-slide;
  }

  .flow-step {
    animation-name: responsive-flow-slide;
  }

  .trend {
    height: 220px;
  }

  .trend-node-list {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .week-row {
    grid-template-columns: repeat(4, 1fr);
  }

  .suggestion {
    grid-template-columns: 46px minmax(0, 1fr);
  }

  .suggestion .el-button {
    display: none;
  }

  .insurance-card small {
    letter-spacing: 3px;
  }
}

:global(:root[data-motion-size="compact"]) .trend polyline {
  animation-duration: 720ms;
}

:global(:root[data-motion-size="compact"]) .flow-step::after {
  animation-name: meter-breathe-compact;
}

@keyframes shine-sweep {
  from {
    transform: translateX(-70%);
  }
  to {
    transform: translateX(75%);
  }
}

@keyframes draw-trend {
  from {
    stroke-dashoffset: 760;
  }
  to {
    stroke-dashoffset: 0;
  }
}

@keyframes fade-rise {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 0.8;
    transform: translateY(0);
  }
}

@keyframes point-pulse {
  0%,
  100% {
    filter: drop-shadow(0 0 0 rgba(50, 157, 228, 0));
  }
  50% {
    filter: drop-shadow(0 0 10px rgba(50, 157, 228, 0.42));
  }
}

@keyframes meter-breathe {
  0%,
  100% {
    transform: scaleX(0.72);
  }
  50% {
    transform: scaleX(1);
  }
}

@keyframes responsive-card-in {
  from {
    opacity: 0;
    transform: translateY(var(--motion-distance, 13px)) scale(0.98);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

@keyframes responsive-card-slide {
  from {
    opacity: 0;
    transform: translateX(10px);
  }
  to {
    opacity: 1;
    transform: translateX(0);
  }
}

@keyframes responsive-flow-in {
  from {
    opacity: 0;
    transform: translateY(calc(var(--motion-distance, 13px) * 0.8));
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes responsive-flow-slide {
  from {
    opacity: 0;
    transform: translateX(-10px);
  }
  to {
    opacity: 1;
    transform: translateX(0);
  }
}

@keyframes flow-light-sweep {
  from {
    transform: translateX(-80%);
  }
  to {
    transform: translateX(80%);
  }
}

@keyframes meter-breathe-compact {
  0%,
  100% {
    transform: scaleX(0.9);
  }
  50% {
    transform: scaleX(1);
  }
}
</style>
