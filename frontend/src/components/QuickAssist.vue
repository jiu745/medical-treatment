<template>
  <div class="assist-dock" :class="dockClasses" :style="dockStyle">
    <button
      ref="toggleRef"
      class="assist-toggle"
      type="button"
      @click="togglePanel"
      @pointerdown="startDockDrag"
    >
      <el-icon><MagicStick /></el-icon>
      <span>工具</span>
      <b v-if="reminderCount" class="assist-badge">{{ reminderCount }}</b>
    </button>

    <transition name="assist-pop">
      <section v-if="panelVisible" ref="panelRef" class="assist-panel" :style="panelStyle">
        <div class="assist-head">
          <strong>辅助工具</strong>
          <button type="button" aria-label="关闭辅助工具" @click="panelVisible = false">
            <el-icon><Close /></el-icon>
          </button>
        </div>

        <div class="assist-grid">
          <button
            v-for="(item, index) in actions"
            :key="item.key"
            :style="{ '--assist-index': index }"
            type="button"
            @click="runAction(item)"
          >
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.label }}</span>
            <b v-if="item.badge" class="grid-badge">{{ item.badge }}</b>
          </button>
        </div>

        <div v-if="recentRoutes.length" class="recent-box">
          <strong>最近访问</strong>
          <button
            v-for="item in recentRoutes"
            :key="item.fullPath"
            type="button"
            @click="goRecent(item)"
          >
            <span>{{ item.title }}</span>
            <small>{{ item.path }}</small>
          </button>
        </div>
      </section>
    </transition>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { resourceConfigs } from '../config/resources.js';

const RECENT_KEY = 'mic_recent_routes';
const POSITION_KEY = 'mic_assist_position';
const DRAG_THRESHOLD = 5;
const VIEWPORT_MARGIN = 8;
const PANEL_GAP = 12;
const props = defineProps({
  reminderCount: {
    type: Number,
    default: 0
  }
});
const router = useRouter();
const route = useRoute();
const panelVisible = ref(false);
const recentRoutes = ref(readRecentRoutes());
const isFullscreen = ref(Boolean(document.fullscreenElement));
const toggleRef = ref();
const panelRef = ref();
const isDragging = ref(false);
const dockPosition = ref(readDockPosition());
const panelBelow = ref(false);
const panelAlignLeft = ref(false);
const panelMaxHeight = ref(360);
const suppressNextClick = ref(false);
let dragState = null;

const actions = computed(() => [
  { key: 'dashboard', label: '首页', icon: 'HomeFilled', route: '/dashboard' },
  { key: 'ai', label: 'AI问答', icon: 'ChatDotRound', route: '/ai-assistant' },
  { key: 'reimbursement', label: '报销', icon: 'CreditCard', route: '/reimbursement' },
  { key: 'benefit', label: '待遇', icon: 'FirstAidKit', route: '/resources/benefitParams' },
  { key: 'people', label: '人员', icon: 'UserFilled', route: '/resources/people' },
  { key: 'notifications', label: '提醒', icon: 'ChatDotRound', event: 'notifications', badge: props.reminderCount },
  { key: 'settings', label: '偏好', icon: 'Operation', event: 'settings' },
  { key: 'refresh', label: '刷新', icon: 'RefreshRight', command: 'refresh' },
  { key: 'top', label: '置顶', icon: 'Top', command: 'top' },
  { key: 'fullscreen', label: isFullscreen.value ? '退出' : '全屏', icon: 'FullScreen', command: 'fullscreen' }
]);

const dockStyle = computed(() => {
  const position = dockPosition.value;
  if (!position) return {};
  return {
    right: `${position.right}px`,
    bottom: `${position.bottom}px`
  };
});

const dockClasses = computed(() => ({
  open: panelVisible.value,
  dragging: isDragging.value,
  'panel-below': panelBelow.value,
  'panel-align-left': panelAlignLeft.value
}));

const panelStyle = computed(() => ({
  '--assist-panel-max-height': `${panelMaxHeight.value}px`
}));

watch(
  () => route.fullPath,
  () => {
    recordRecentRoute();
  },
  { immediate: true }
);

watch(panelVisible, (visible) => {
  if (visible) nextTick(syncPanelPlacement);
});

onMounted(() => {
  if (!dockPosition.value) dockPosition.value = defaultDockPosition();
  clampAndSaveDockPosition(false);
  document.addEventListener('fullscreenchange', handleFullscreenChange);
  window.addEventListener('resize', handleViewportResize);
});

onBeforeUnmount(() => {
  removeDragListeners();
  document.removeEventListener('fullscreenchange', handleFullscreenChange);
  window.removeEventListener('resize', handleViewportResize);
});

function handleFullscreenChange() {
  isFullscreen.value = Boolean(document.fullscreenElement);
  nextTick(syncPanelPlacement);
}

function handleViewportResize() {
  clampAndSaveDockPosition(false);
  syncPanelPlacement();
}

function togglePanel(event) {
  if (suppressNextClick.value) {
    event.preventDefault();
    suppressNextClick.value = false;
    return;
  }
  panelVisible.value = !panelVisible.value;
}

function runAction(item) {
  if (item.route) {
    router.push(item.route);
    panelVisible.value = false;
    return;
  }
  if (item.event) {
    window.dispatchEvent(new CustomEvent('open-shell-panel', { detail: item.event }));
    return;
  }
  if (item.command === 'refresh') {
    window.dispatchEvent(new CustomEvent('mic-refresh-page'));
    ElMessage.success('已刷新当前页面数据');
    return;
  }
  if (item.command === 'top') {
    window.scrollTo({ top: 0, behavior: 'smooth' });
    return;
  }
  if (item.command === 'fullscreen') {
    toggleFullscreen();
  }
}

function goRecent(item) {
  router.push(item.fullPath);
  panelVisible.value = false;
}

function recordRecentRoute() {
  if (route.path === '/login') return;
  const entry = {
    fullPath: route.fullPath,
    path: route.path,
    title: titleForRoute(route)
  };
  const next = [entry, ...recentRoutes.value.filter((item) => item.fullPath !== entry.fullPath)].slice(0, 6);
  recentRoutes.value = next;
  localStorage.setItem(RECENT_KEY, JSON.stringify(next));
}

function titleForRoute(currentRoute) {
  if (currentRoute.path.startsWith('/resources/')) {
    const resource = currentRoute.params.resource;
    return resourceConfigs[resource]?.title || '资源维护';
  }
  return currentRoute.meta?.title || '医保中心';
}

function readRecentRoutes() {
  try {
    const parsed = JSON.parse(localStorage.getItem(RECENT_KEY) || '[]');
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    localStorage.removeItem(RECENT_KEY);
    return [];
  }
}

async function toggleFullscreen() {
  if (document.fullscreenElement) {
    await document.exitFullscreen();
    return;
  }
  await document.documentElement.requestFullscreen();
}

function startDockDrag(event) {
  if (event.pointerType === 'mouse' && event.button !== 0) return;
  const rect = toggleRef.value?.getBoundingClientRect();
  if (!rect) return;

  dragState = {
    pointerId: event.pointerId,
    startX: event.clientX,
    startY: event.clientY,
    originRight: window.innerWidth - rect.right,
    originBottom: window.innerHeight - rect.bottom,
    moved: false
  };
  isDragging.value = true;
  event.currentTarget.setPointerCapture?.(event.pointerId);
  window.addEventListener('pointermove', handleDockDrag);
  window.addEventListener('pointerup', finishDockDrag);
  window.addEventListener('pointercancel', cancelDockDrag);
}

function handleDockDrag(event) {
  if (!dragState) return;
  const dx = event.clientX - dragState.startX;
  const dy = event.clientY - dragState.startY;
  if (!dragState.moved && Math.hypot(dx, dy) < DRAG_THRESHOLD) return;

  dragState.moved = true;
  dockPosition.value = clampDockPosition({
    right: dragState.originRight - dx,
    bottom: dragState.originBottom - dy
  });
  syncPanelPlacement();
}

function finishDockDrag() {
  if (!dragState) return;
  if (dragState.moved) {
    suppressNextClick.value = true;
    saveDockPosition();
    window.setTimeout(() => {
      suppressNextClick.value = false;
    }, 0);
  }
  dragState = null;
  isDragging.value = false;
  removeDragListeners();
}

function cancelDockDrag() {
  dragState = null;
  isDragging.value = false;
  removeDragListeners();
}

function removeDragListeners() {
  window.removeEventListener('pointermove', handleDockDrag);
  window.removeEventListener('pointerup', finishDockDrag);
  window.removeEventListener('pointercancel', cancelDockDrag);
}

function defaultDockPosition() {
  return { right: 26, bottom: 26 };
}

function clampAndSaveDockPosition(shouldSave = true) {
  dockPosition.value = clampDockPosition(dockPosition.value || defaultDockPosition());
  if (shouldSave) saveDockPosition();
}

function clampDockPosition(position) {
  const rect = toggleRef.value?.getBoundingClientRect();
  const width = rect?.width || 88;
  const height = rect?.height || 46;
  const maxRight = Math.max(VIEWPORT_MARGIN, window.innerWidth - width - VIEWPORT_MARGIN);
  const maxBottom = Math.max(VIEWPORT_MARGIN, window.innerHeight - height - VIEWPORT_MARGIN);
  return {
    right: clamp(Number(position.right) || 0, VIEWPORT_MARGIN, maxRight),
    bottom: clamp(Number(position.bottom) || 0, VIEWPORT_MARGIN, maxBottom)
  };
}

function syncPanelPlacement() {
  const toggleRect = toggleRef.value?.getBoundingClientRect();
  if (!toggleRect) return;
  const panelWidth = Math.min(360, window.innerWidth - 32);
  const panelHeight = panelRef.value?.getBoundingClientRect()?.height || 360;
  const spaceAbove = Math.max(0, toggleRect.top - VIEWPORT_MARGIN - PANEL_GAP);
  const spaceBelow = Math.max(0, window.innerHeight - toggleRect.bottom - VIEWPORT_MARGIN - PANEL_GAP);
  const canFitAbove = spaceAbove >= panelHeight;
  const canFitBelow = spaceBelow >= panelHeight;
  const shouldOpenBelow = canFitBelow || (!canFitAbove && spaceBelow > spaceAbove);
  panelBelow.value = shouldOpenBelow;
  panelMaxHeight.value = Math.max(240, Math.min(panelHeight, shouldOpenBelow ? spaceBelow : spaceAbove));
  panelAlignLeft.value = toggleRect.right - panelWidth < VIEWPORT_MARGIN && toggleRect.left + panelWidth <= window.innerWidth - VIEWPORT_MARGIN;
}

function saveDockPosition() {
  if (!dockPosition.value) return;
  localStorage.setItem(POSITION_KEY, JSON.stringify(dockPosition.value));
}

function readDockPosition() {
  try {
    const parsed = JSON.parse(localStorage.getItem(POSITION_KEY) || 'null');
    if (!parsed || typeof parsed !== 'object') return null;
    if (!Number.isFinite(Number(parsed.right)) || !Number.isFinite(Number(parsed.bottom))) return null;
    return {
      right: Number(parsed.right),
      bottom: Number(parsed.bottom)
    };
  } catch {
    localStorage.removeItem(POSITION_KEY);
    return null;
  }
}

function clamp(value, min, max) {
  return Math.min(max, Math.max(min, value));
}
</script>

<style scoped>
.assist-dock {
  position: fixed;
  right: 26px;
  bottom: 26px;
  z-index: 20;
  display: block;
  max-width: calc(100vw - 16px);
}

.assist-toggle {
  position: relative;
  display: inline-flex;
  height: 46px;
  align-items: center;
  gap: 8px;
  padding: 0 16px;
  border: 0;
  border-radius: 14px;
  background: var(--brand-strong);
  color: #fff;
  box-shadow: 0 18px 36px rgba(47, 72, 120, 0.22);
  cursor: grab;
  font-weight: 800;
  touch-action: none;
  user-select: none;
  transition: transform 0.2s ease, box-shadow 0.2s ease, background 0.2s ease;
}

.assist-dock.dragging .assist-toggle {
  cursor: grabbing;
}

.assist-toggle::after {
  position: absolute;
  inset: -5px;
  content: "";
  border: 1px solid rgba(50, 157, 228, 0.34);
  border-radius: 18px;
  opacity: 0;
  transform: scale(0.88);
}

.assist-toggle:hover,
.assist-dock.open .assist-toggle {
  transform: translateY(-2px);
  box-shadow: 0 22px 44px rgba(47, 72, 120, 0.26);
}

.assist-dock.open .assist-toggle::after {
  animation: assist-ring 1.8s ease infinite;
}

.assist-badge,
.grid-badge {
  display: grid;
  min-width: 20px;
  height: 20px;
  place-items: center;
  border-radius: 999px;
  background: #ff4d5f;
  color: #fff;
  font-size: 12px;
  line-height: 1;
}

.assist-badge {
  position: absolute;
  top: -7px;
  right: -7px;
  padding: 0 6px;
  box-shadow: 0 6px 14px rgba(255, 77, 95, 0.35);
}

.assist-panel {
  position: absolute;
  right: 0;
  bottom: calc(100% + 12px);
  box-sizing: border-box;
  width: min(360px, calc(100vw - 32px));
  max-height: var(--assist-panel-max-height, calc(100vh - 32px));
  padding: 14px;
  border: 1px solid #e6ebf5;
  border-radius: 18px;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, 0.98), rgba(248, 251, 255, 0.96)),
    repeating-linear-gradient(135deg, rgba(84, 184, 242, 0.055) 0 1px, transparent 1px 18px);
  box-shadow: 0 24px 60px rgba(47, 72, 120, 0.2);
  backdrop-filter: blur(16px);
  overflow-y: auto;
  scrollbar-gutter: stable;
}

.assist-dock.panel-below .assist-panel {
  top: calc(100% + 12px);
  bottom: auto;
}

.assist-dock.panel-align-left .assist-panel {
  right: auto;
  left: 0;
}

.assist-panel::before {
  position: absolute;
  top: 0;
  right: 20px;
  left: 20px;
  height: 3px;
  content: "";
  border-radius: 0 0 999px 999px;
  background: linear-gradient(90deg, #19bf75, var(--brand), #8a66dc);
  animation: assist-scan 2.6s ease-in-out infinite;
}

.assist-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.assist-head button {
  display: grid;
  width: 30px;
  height: 30px;
  place-items: center;
  border: 0;
  border-radius: 10px;
  background: #f2f6fb;
  color: #76829a;
  cursor: pointer;
}

.assist-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.assist-grid button {
  position: relative;
  display: grid;
  min-height: 74px;
  place-items: center;
  gap: 6px;
  border: 1px solid #e5eaf4;
  border-radius: 14px;
  background: #fff;
  color: var(--ink);
  cursor: pointer;
  font-weight: 700;
  animation: assist-item-in calc(var(--motion-duration, 280ms) + 80ms) ease both;
  animation-delay: calc(var(--assist-index, 0) * 34ms);
  transition: transform 0.2s ease, color 0.2s ease, border-color 0.2s ease, background 0.2s ease;
}

.grid-badge {
  position: absolute;
  top: 8px;
  right: 8px;
  padding: 0 6px;
}

.assist-grid button:hover {
  transform: translateY(-3px);
  border-color: rgba(84, 184, 242, 0.62);
  background: var(--brand-soft);
  color: var(--brand-strong);
}

.assist-grid .el-icon {
  font-size: 22px;
}

.recent-box {
  display: grid;
  gap: 8px;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid #edf1f7;
}

.recent-box > strong {
  color: var(--muted);
  font-size: 13px;
}

.recent-box button {
  display: grid;
  gap: 3px;
  padding: 9px 10px;
  border: 0;
  border-radius: 12px;
  background: #f8faff;
  color: var(--ink);
  text-align: left;
  cursor: pointer;
}

.recent-box button:hover {
  transform: translateX(3px);
  background: var(--brand-soft);
}

.recent-box span,
.recent-box small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-box small {
  color: var(--muted);
}

@media (max-width: 760px) {
  .assist-dock {
    max-width: calc(100vw - 16px);
  }

  .assist-panel {
    width: min(360px, calc(100vw - 32px));
    border-radius: 20px;
  }

  .assist-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .assist-grid button {
    min-height: 68px;
    animation-name: assist-item-slide;
  }
}

.assist-pop-enter-active,
.assist-pop-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.assist-pop-enter-from,
.assist-pop-leave-to {
  opacity: 0;
  transform: translateY(12px) scale(0.96);
}

@keyframes assist-ring {
  from {
    opacity: 0.72;
    transform: scale(0.88);
  }
  to {
    opacity: 0;
    transform: scale(1.18);
  }
}

@keyframes assist-scan {
  0%,
  100% {
    transform: scaleX(0.32);
  }
  50% {
    transform: scaleX(1);
  }
}

@keyframes assist-item-in {
  from {
    opacity: 0;
    transform: translateY(var(--motion-distance, 10px)) scale(0.96);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

@keyframes assist-item-slide {
  from {
    opacity: 0;
    transform: translateX(8px);
  }
  to {
    opacity: 1;
    transform: translateX(0);
  }
}
</style>
