<template>
  <div class="medical-shell" :data-motion-size="motionSize">
    <ResponsiveMotionLayer :motion-size="motionSize" />

    <aside class="medical-sidebar">
      <div class="brand">
        <div class="brand-mark" aria-hidden="true">
          <el-icon><FirstAidKit /></el-icon>
        </div>
        <div>
          <strong>医保中心</strong>
          <span>报销系统</span>
        </div>
      </div>

      <el-scrollbar class="nav-scroll">
        <div class="side-menu">
          <template v-for="item in menuGroups" :key="item.title">
            <router-link v-if="!item.children" class="side-link" :to="item.route">
              <el-icon><component :is="item.icon" /></el-icon>
              <span>{{ item.title }}</span>
            </router-link>
            <div v-else class="side-group">
              <div class="side-group__title">
                <el-icon><component :is="item.icon" /></el-icon>
                <span>{{ item.title }}</span>
              </div>
              <router-link v-for="child in item.children" :key="child.route" class="side-child" :to="child.route">
                {{ child.title }}
              </router-link>
            </div>
          </template>
        </div>
      </el-scrollbar>

      <button class="logout-button" type="button" @click="logout">
        <el-icon><SwitchButton /></el-icon>
        <span>退出</span>
      </button>
    </aside>

    <section class="medical-main">
      <header class="topbar">
        <div class="topbar-search-wrap" @mouseenter="handleSearchMouseEnter" @mouseleave="handleSearchMouseLeave">
          <div class="topbar-search" :class="{ focused: searchPanelVisible }">
            <el-icon><Search /></el-icon>
            <input
              v-model="globalKeyword"
              placeholder="搜索人员、报销单、目录项目"
              @click="openSearchPanel"
              @focus="openSearchPanel"
              @keyup="handleSearchTyping"
              @keyup.enter="goSearch"
            />
            <button v-if="globalKeyword" class="clear-search" type="button" aria-label="清空搜索" @click="clearSearch">
              <el-icon><Close /></el-icon>
            </button>
          </div>

          <transition name="search-pop">
            <div v-if="searchPanelVisible" class="search-panel">
              <div v-if="!globalKeyword.trim()" class="search-empty">
                输入姓名、个人ID、结算单号或目录项目编码进行全局检索
              </div>
              <template v-else>
                <div class="search-head">
                  <span>{{ searchLoading ? '检索中...' : `找到 ${searchTotal} 条相关结果` }}</span>
                  <button type="button" @click="searchPanelVisible = false">收起</button>
                </div>
                <div v-if="!searchLoading && searchTotal === 0" class="search-empty">没有匹配结果</div>
                <button
                  v-for="item in searchResults"
                  :key="`${item.type}-${item.key}`"
                  class="search-result"
                  type="button"
                  @mousedown.prevent="selectSearchResult(item)"
                >
                  <span class="search-result__type">{{ item.typeLabel }}</span>
                  <strong>{{ item.title }}</strong>
                  <small>{{ item.description }}</small>
                </button>
              </template>
            </div>
          </transition>
        </div>

        <el-date-picker
          v-model="workDate"
          class="topbar-date"
          type="date"
          value-format="YYYY-MM-DD"
          clearable
          placeholder="业务日期"
        />
        <div class="topbar-spacer" />
        <div class="topbar-pulse" role="status" aria-label="业务状态">
          <span class="pulse-dot" />
          <strong>{{ unreadCount }}</strong>
          <small>待处理</small>
          <i />
        </div>
        <div class="user-chip">
          <span class="user-avatar">{{ userInitial }}</span>
          <span>{{ auth.user?.name || '医保经办员' }}</span>
        </div>
      </header>

      <main class="workspace">
        <router-view v-slot="{ Component, route: viewRoute }">
          <transition name="workspace-shift" mode="out-in">
            <component :is="Component" :key="viewRoute.path" />
          </transition>
        </router-view>
      </main>
    </section>

    <QuickAssist :reminder-count="unreadCount" />

    <el-drawer v-model="notificationVisible" title="消息中心" size="420px">
      <div class="notice-summary">
        <div>
          <strong>{{ notificationTitle }}</strong>
          <span>{{ notificationSummary }}</span>
          <small v-if="notificationUpdatedAt">更新时间：{{ notificationUpdatedAt }}</small>
        </div>
        <el-button size="small" :loading="notificationsLoading" @click="loadNotifications">刷新</el-button>
      </div>
      <div class="drawer-list">
        <div v-if="notificationsLoading" class="notice-loading">正在读取后端业务数据...</div>
        <el-empty v-else-if="!notifications.length" description="暂无需要处理的提醒" />
        <template v-else>
          <button
            v-for="notice in notifications"
            :key="notice.id"
            class="notice-item"
            :class="{ read: notice.read }"
            type="button"
            @click="handleNotice(notice)"
          >
            <el-icon><component :is="notice.icon" /></el-icon>
            <span>
              <strong>{{ notice.title }}</strong>
              <small>{{ notice.content }}</small>
              <em v-if="notice.sample">{{ notice.sample }}</em>
            </span>
            <span class="notice-side">
              <b>{{ notice.metric }}</b>
              <el-tag :type="notice.type" effect="light">{{ notice.action }}</el-tag>
            </span>
          </button>
        </template>
      </div>
    </el-drawer>

    <el-drawer v-model="settingsVisible" title="系统设置" size="430px">
      <div class="settings-panel">
        <section>
          <h3>界面偏好</h3>
          <div class="setting-row">
            <span>紧凑模式</span>
            <el-switch v-model="uiSettings.compact" @change="applySettings" />
          </div>
          <div class="setting-row">
            <span>高亮必填项</span>
            <el-switch v-model="uiSettings.highlightRequired" @change="applySettings" />
          </div>
          <div class="setting-row block">
            <span>主题色</span>
            <div class="theme-switcher" role="group" aria-label="主题色">
              <button
                v-for="option in themeOptions"
                :key="option.value"
                type="button"
                :class="{ active: option.value === uiSettings.theme }"
                :style="{ '--theme-color': option.color }"
                @click="setTheme(option.value)"
              >
                <span />
                {{ option.label }}
              </button>
            </div>
          </div>
          <div class="setting-row block">
            <span>字体缩放</span>
            <el-slider v-model="uiSettings.fontScale" :min="92" :max="112" :step="2" @change="applySettings" />
          </div>
        </section>

        <section>
          <h3>快捷入口</h3>
          <div class="quick-actions">
            <el-button @click="routeTo('/resources/benefitParams')">待遇参数</el-button>
            <el-button @click="routeTo('/resources/specialApprovals')">特检特治审批</el-button>
            <el-button type="primary" :loading="importing" @click="importSources">重新导入源文件</el-button>
          </div>
        </section>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { api } from '../api/index.js';
import QuickAssist from '../components/QuickAssist.vue';
import ResponsiveMotionLayer from '../components/ResponsiveMotionLayer.vue';
import { menuGroups } from '../config/resources.js';
import { useAuthStore } from '../stores/auth.js';
import { useGlobalSearch } from '../features/shell/useGlobalSearch.js';
import { useNotifications } from '../features/shell/useNotifications.js';
import { useTopFilters } from '../features/shell/useTopFilters.js';
import { useUiSettings } from '../features/shell/useUiSettings.js';
import { useResponsiveMotion } from '../features/motion/useResponsiveMotion.js';

const router = useRouter();
const route = useRoute();
const auth = useAuthStore();

const { motionSize } = useResponsiveMotion();
const { workDate, routeTo } = useTopFilters(route, router);
const {
  globalKeyword,
  searchPanelVisible,
  searchLoading,
  searchResults,
  searchTotal,
  handleSearchMouseEnter,
  handleSearchMouseLeave,
  openSearchPanel,
  handleSearchTyping,
  clearSearch,
  goSearch,
  selectSearchResult
} = useGlobalSearch(routeTo);
const { uiSettings, themeOptions, setTheme, applySettings } = useUiSettings();
const {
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
} = useNotifications({ auth, routeTo });

const settingsVisible = ref(false);
const importing = ref(false);
const userInitial = computed(() => (auth.user?.name || '医保').slice(0, 1));

function openSettings() {
  settingsVisible.value = true;
}

async function importSources() {
  importing.value = true;
  try {
    const result = await api.importSources();
    ElMessage.success(`已重新导入：药品 ${result.drugs} 条，诊疗项目 ${result.diagnosisProjects} 条`);
  } finally {
    importing.value = false;
  }
}

function logout() {
  auth.logout();
  router.replace('/login');
}

function handleShellPanel(event) {
  if (event.detail === 'notifications') openNotifications();
  if (event.detail === 'settings') openSettings();
}

onMounted(() => {
  loadNotifications();
  window.addEventListener('open-shell-panel', handleShellPanel);
  window.addEventListener('mic-refresh-page', loadNotifications);
});

onBeforeUnmount(() => {
  window.removeEventListener('open-shell-panel', handleShellPanel);
  window.removeEventListener('mic-refresh-page', loadNotifications);
});
</script>

<style scoped>
.medical-shell {
  position: relative;
  display: grid;
  min-height: 100vh;
  grid-template-columns: 244px minmax(0, 1fr);
  overflow-x: clip;
  background:
    linear-gradient(180deg, rgba(244, 246, 253, 0.96), rgba(240, 247, 255, 0.98)),
    repeating-linear-gradient(90deg, rgba(84, 184, 242, 0.045) 0 1px, transparent 1px 34px),
    repeating-linear-gradient(0deg, rgba(77, 67, 142, 0.035) 0 1px, transparent 1px 34px);
}

.medical-shell::before {
  position: fixed;
  inset: 0;
  z-index: 0;
  content: "";
  pointer-events: none;
  background:
    radial-gradient(circle at 50% 18%, rgba(84, 184, 242, 0.18), transparent 26%),
    radial-gradient(circle at 88% 72%, rgba(138, 102, 220, 0.1), transparent 30%);
  opacity: calc(0.36 * var(--motion-depth, 1));
  transition: opacity var(--motion-duration, 280ms) ease;
}

.medical-sidebar,
.medical-main {
  position: relative;
  z-index: 1;
}

.medical-sidebar {
  position: sticky;
  top: 0;
  display: flex;
  height: 100vh;
  flex-direction: column;
  overflow: hidden;
  background: linear-gradient(180deg, var(--brand), var(--brand-strong));
  color: #fff;
}

.medical-sidebar::before {
  position: absolute;
  top: 116px;
  left: -48px;
  width: 260px;
  height: 260px;
  content: "";
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.18);
  animation: sidebar-orbit 8s ease-in-out infinite;
}

.medical-sidebar::after {
  position: absolute;
  bottom: 90px;
  left: -58px;
  width: 140px;
  height: 140px;
  content: "";
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.16);
  animation: sidebar-orbit 9s ease-in-out infinite reverse;
}

.brand {
  position: relative;
  z-index: 1;
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 28px 24px 22px;
}

.brand-mark {
  display: grid;
  width: 44px;
  height: 44px;
  flex: 0 0 auto;
  place-items: center;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.22);
  color: #fff;
  font-size: 24px;
}

.brand strong,
.brand span {
  display: block;
}

.brand strong {
  font-size: 17px;
}

.brand span {
  margin-top: 4px;
  opacity: 0.78;
  font-size: 12px;
}

.nav-scroll {
  position: relative;
  z-index: 1;
  flex: 1;
}

.side-menu {
  display: grid;
  gap: 8px;
  padding: 20px 20px 16px;
}

.side-link,
.side-group__title,
.logout-button {
  position: relative;
  display: flex;
  min-height: 48px;
  gap: 14px;
  align-items: center;
  border: 0;
  border-radius: 16px;
  color: rgba(255, 255, 255, 0.82);
  font-size: 15px;
  font-weight: 700;
}

.side-link,
.side-group__title {
  padding: 0 16px;
}

.side-link.router-link-active,
.side-link:hover {
  background: rgba(255, 255, 255, 0.22);
  color: #fff;
}

.side-link.router-link-active::before,
.side-child.router-link-active::before {
  position: absolute;
  top: 12px;
  bottom: 12px;
  left: 6px;
  width: 3px;
  content: "";
  border-radius: 999px;
  background: #fff;
  box-shadow: 0 0 14px rgba(255, 255, 255, 0.72);
}

.side-group {
  border-radius: 18px;
}

.side-group__title {
  color: rgba(255, 255, 255, 0.95);
}

.side-child {
  position: relative;
  display: block;
  margin: 4px 0 4px 48px;
  padding: 8px 12px;
  border-radius: 12px;
  color: rgba(255, 255, 255, 0.78);
  font-size: 13px;
}

.side-child.router-link-active,
.side-child:hover {
  background: rgba(255, 255, 255, 0.23);
  color: #fff;
}

.logout-button {
  position: relative;
  z-index: 1;
  margin: 18px 20px 28px;
  padding: 0 18px;
  background: rgba(255, 255, 255, 0.14);
  cursor: pointer;
}

.medical-main {
  min-width: 0;
}

.topbar {
  display: flex;
  gap: 18px;
  align-items: center;
  min-height: 96px;
  padding: 20px 38px 16px;
}

.topbar-search-wrap {
  position: relative;
  z-index: 4;
}

.topbar-search {
  display: flex;
  width: min(420px, 38vw);
  height: 54px;
  align-items: center;
  gap: 12px;
  padding: 0 14px 0 18px;
  border: 1px solid transparent;
  border-radius: 14px;
  background: #fff;
  color: var(--brand-strong);
  box-shadow: 0 14px 30px rgba(47, 72, 120, 0.08);
  transition: width 0.24s ease, border-color 0.2s ease, box-shadow 0.2s ease, transform 0.2s ease;
}

.topbar-search.focused {
  border-color: var(--brand);
  transform: translateY(-1px);
  box-shadow: 0 18px 36px rgba(47, 72, 120, 0.12);
}

.topbar-search input {
  width: 100%;
  border: 0;
  outline: 0;
  color: var(--ink);
  background: transparent;
}

.clear-search {
  display: grid;
  width: 28px;
  height: 28px;
  place-items: center;
  border: 0;
  border-radius: 50%;
  background: #f1f5fb;
  color: #8a95aa;
  cursor: pointer;
}

.search-panel {
  position: absolute;
  top: 64px;
  left: 0;
  width: min(520px, 86vw);
  max-height: 460px;
  overflow: auto;
  padding: 12px;
  border: 1px solid #e8ecf6;
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 24px 60px rgba(47, 72, 120, 0.18);
  transform-origin: top left;
  backdrop-filter: blur(16px);
}

.topbar-search-wrap:not(:hover) .search-panel {
  display: none;
}

.search-head {
  display: flex;
  justify-content: space-between;
  padding: 6px 8px 10px;
  color: var(--muted);
  font-size: 13px;
}

.search-head button {
  border: 0;
  background: transparent;
  color: var(--brand-strong);
  cursor: pointer;
}

.search-empty {
  padding: 20px;
  color: var(--muted);
  text-align: center;
}

.search-result {
  display: grid;
  width: 100%;
  grid-template-columns: 58px minmax(0, 1fr);
  gap: 4px 12px;
  padding: 12px;
  border: 0;
  border-radius: 14px;
  background: transparent;
  color: var(--ink);
  text-align: left;
  cursor: pointer;
}

.search-result:hover {
  background: #f6f9ff;
  transform: translateX(3px);
}

.search-result__type {
  grid-row: span 2;
  align-self: center;
  padding: 5px 8px;
  border-radius: 10px;
  background: var(--brand-soft, #ecf8ff);
  color: var(--brand-strong);
  font-size: 12px;
  text-align: center;
}

.search-pop-enter-active,
.search-pop-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}

.search-pop-enter-from,
.search-pop-leave-to {
  opacity: 0;
  transform: translateY(-8px) scale(0.98);
}

.search-result strong,
.search-result small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.search-result small {
  color: var(--muted);
}

.topbar-date {
  width: 180px;
}

.topbar-spacer {
  flex: 1;
}

.topbar-pulse {
  position: relative;
  display: grid;
  min-width: 124px;
  grid-template-columns: 12px auto 1fr;
  gap: 6px 8px;
  align-items: center;
  overflow: hidden;
  padding: 9px 12px;
  border: 1px solid #e4ebf6;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.76);
  box-shadow: 0 12px 28px rgba(47, 72, 120, 0.07);
}

.topbar-pulse strong {
  color: var(--purple);
  font-size: 18px;
}

.topbar-pulse small {
  color: var(--muted);
  font-weight: 700;
}

.topbar-pulse i {
  position: absolute;
  right: 12px;
  bottom: 8px;
  left: 30px;
  height: 3px;
  overflow: hidden;
  border-radius: 999px;
  background: #eef3f9;
}

.topbar-pulse i::before {
  display: block;
  width: 48%;
  height: 100%;
  content: "";
  border-radius: inherit;
  background: linear-gradient(90deg, #19bf75, var(--brand));
  animation: status-scan 2.4s ease-in-out infinite;
}

.pulse-dot {
  position: relative;
  display: block;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: #19bf75;
  box-shadow: 0 0 0 5px rgba(25, 191, 117, 0.12);
}

.pulse-dot::after {
  position: absolute;
  inset: -6px;
  content: "";
  border: 1px solid rgba(25, 191, 117, 0.38);
  border-radius: inherit;
  animation: pulse-ring 1.8s ease infinite;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 12px;
  font-weight: 800;
}

.user-avatar {
  display: grid;
  width: 44px;
  height: 44px;
  place-items: center;
  border-radius: 50%;
  background: var(--brand-soft, #ecf8ff);
  color: var(--brand-strong);
  font-weight: 900;
}

.workspace {
  padding: 0 38px 38px;
}

.workspace-shift-enter-active,
.workspace-shift-leave-active {
  transition: opacity 0.22s ease, transform 0.22s ease, filter 0.22s ease;
}

.workspace-shift-enter-from {
  opacity: 0;
  filter: blur(4px);
  transform: translateY(var(--motion-distance, 10px));
}

.workspace-shift-leave-to {
  opacity: 0;
  filter: blur(3px);
  transform: translateY(calc(var(--motion-distance, 10px) * -0.6));
}

.drawer-list {
  display: grid;
  gap: 12px;
}

.notice-summary {
  display: flex;
  gap: 14px;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  padding: 16px;
  border: 1px solid #e6edf7;
  border-radius: 16px;
  background: #f7fbff;
}

.notice-summary strong,
.notice-summary span,
.notice-summary small {
  display: block;
}

.notice-summary strong {
  color: var(--ink);
  font-size: 18px;
}

.notice-summary span {
  margin-top: 5px;
  color: var(--muted);
}

.notice-summary small {
  margin-top: 6px;
  color: #9aa6b9;
}

.notice-loading {
  display: grid;
  min-height: 100px;
  place-items: center;
  border: 1px dashed #dce4f2;
  border-radius: 16px;
  color: var(--muted);
}

.notice-item {
  display: grid;
  grid-template-columns: 42px minmax(0, 1fr) 76px;
  gap: 12px;
  align-items: center;
  padding: 14px;
  border: 1px solid #e8ecf6;
  border-radius: 16px;
  background: #fff;
  cursor: pointer;
  text-align: left;
}

.notice-item:hover {
  border-color: rgba(84, 184, 242, 0.5);
  background: #f7fbff;
}

.notice-item.read {
  opacity: 0.62;
}

.notice-item > .el-icon {
  width: 42px;
  height: 42px;
  border-radius: 14px;
  background: #eef8ff;
  color: var(--brand-strong);
  font-size: 22px;
}

.notice-item strong,
.notice-item small {
  display: block;
}

.notice-item small {
  margin-top: 5px;
  color: var(--muted);
  line-height: 1.45;
}

.notice-item em {
  display: block;
  margin-top: 7px;
  color: #66728b;
  font-size: 12px;
  font-style: normal;
}

.notice-side {
  display: grid;
  justify-items: end;
  gap: 7px;
}

.notice-side b {
  color: var(--purple);
  font-size: 18px;
}

.settings-panel {
  display: grid;
  gap: 24px;
}

.settings-panel h3 {
  margin: 0 0 14px;
}

.setting-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 44px;
  color: var(--ink);
}

.setting-row.block {
  display: block;
}

.setting-row.block > span {
  display: block;
  margin-bottom: 10px;
}

.theme-switcher {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.theme-switcher button {
  display: inline-flex;
  min-width: 92px;
  height: 36px;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border: 1px solid #e5eaf5;
  border-radius: 10px;
  background: #fff;
  color: var(--ink);
  cursor: pointer;
  font-weight: 700;
}

.theme-switcher button span {
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: var(--theme-color);
  box-shadow: 0 0 0 4px color-mix(in srgb, var(--theme-color) 18%, transparent);
}

.theme-switcher button.active {
  border-color: var(--brand);
  background: var(--brand-soft, #ecf8ff);
  color: var(--brand-strong);
}

.quick-actions {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

@media (max-width: 980px) {
  .medical-shell {
    grid-template-columns: 86px minmax(0, 1fr);
  }

  .brand div,
  .side-link span,
  .side-group__title span,
  .side-child,
  .logout-button span {
    display: none;
  }

  .side-link,
  .side-group__title,
  .logout-button {
    justify-content: center;
  }

  .topbar {
    flex-wrap: wrap;
    padding: 16px;
  }

  .topbar-search,
  .topbar-search-wrap {
    width: 100%;
  }

  .topbar-date {
    flex: 1 1 150px;
    width: auto;
  }

  .workspace {
    padding: 0 16px 24px;
  }

  .topbar-pulse {
    min-width: 112px;
  }
}

@media (max-width: 560px) {
  .medical-shell {
    grid-template-columns: 72px minmax(0, 1fr);
  }

  .topbar {
    gap: 10px;
    padding: 12px;
  }

  .topbar-date,
  .topbar-pulse,
  .user-chip {
    flex: 1 1 100%;
    min-width: 0;
  }

  .workspace {
    padding: 0 12px 18px;
  }

  .side-menu {
    padding-inline: 12px;
  }

  .logout-button {
    margin-inline: 12px;
  }
}

:global(:root[data-motion-size="compact"]) .medical-shell::before {
  opacity: 0.16;
  background:
    radial-gradient(circle at 50% 8%, rgba(84, 184, 242, 0.16), transparent 30%),
    linear-gradient(180deg, transparent, rgba(255, 255, 255, 0.35));
}

:global(:root[data-motion-size="compact"]) .workspace-shift-enter-from {
  filter: none;
  transform: translateX(8px);
}

:global(:root[data-motion-size="compact"]) .workspace-shift-leave-to {
  filter: none;
  transform: translateX(-8px);
}

@keyframes status-scan {
  0% {
    transform: translateX(-100%);
  }
  50% {
    transform: translateX(78%);
  }
  100% {
    transform: translateX(150%);
  }
}

@keyframes pulse-ring {
  from {
    opacity: 0.78;
    transform: scale(0.72);
  }
  to {
    opacity: 0;
    transform: scale(1.55);
  }
}

@keyframes sidebar-orbit {
  0%,
  100% {
    transform: translate3d(0, 0, 0) scale(1);
  }
  50% {
    transform: translate3d(10px, 16px, 0) scale(1.06);
  }
}
</style>
