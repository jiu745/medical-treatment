<template>
  <div class="ai-page">
    <div class="toolbar-card surface">
      <div>
        <h1 class="page-title">医保AI问答</h1>
        <p class="page-subtitle">只回答医保中心业务问题，基于本地数据库中的目录、审批、人员、机构和报销数据生成依据。</p>
      </div>
      <div class="ai-toolbar">
        <el-button :icon="Delete" @click="clearChat">清空会话</el-button>
      </div>
    </div>

    <div class="ai-layout">
      <section class="surface content-card ai-chat-card">
        <div class="ai-model-strip">
          <div>
            <span class="model-dot" />
            <strong>医保业务助手</strong>
            <small>本地知识检索 / 规则判断 / 数据来源可追溯</small>
          </div>
        </div>

        <div ref="chatBodyRef" class="chat-body">
          <article
            v-for="message in messages"
            :key="message.id"
            :class="['chat-message', message.role, { blocked: message.blocked }]"
          >
            <span class="message-avatar">{{ message.role === 'user' ? userInitial : 'AI' }}</span>
            <div class="message-bubble">
              <div class="message-meta">
                <strong>{{ message.role === 'user' ? '我的问题' : '医保AI' }}</strong>
                <small>{{ message.time }}</small>
              </div>
              <p>{{ message.content }}</p>

              <div v-if="message.answer" class="answer-meta">
                <el-tag effect="plain">{{ message.answer.intent?.label || '医保问答' }}</el-tag>
                <span>置信度 {{ percent(message.answer.confidence) }}</span>
                <span v-if="message.answer.sources?.length">命中 {{ message.answer.sources.length }} 条依据</span>
              </div>

              <div v-if="message.answer?.quickActions?.length" class="message-actions">
                <el-button
                  v-for="action in message.answer.quickActions"
                  :key="action.label"
                  size="small"
                  plain
                  @click="goRoute(action.route)"
                >
                  {{ action.label }}
                </el-button>
              </div>
            </div>
          </article>

          <article v-if="loading" class="chat-message assistant">
            <span class="message-avatar">AI</span>
            <div class="message-bubble typing-bubble">
              <span />
              <span />
              <span />
            </div>
          </article>
        </div>

        <div class="question-panel">
          <div class="prompt-chips">
            <button v-for="item in promptChips" :key="item" type="button" @click="askPreset(item)">
              {{ item }}
            </button>
          </div>
          <div class="composer">
            <el-input
              v-model="question"
              type="textarea"
              resize="none"
              :rows="3"
              maxlength="500"
              show-word-limit
              placeholder="请输入医保相关问题，例如：乙类药品可以报销吗？住院三级医院起付标准是多少？"
              @keydown.ctrl.enter.prevent="ask"
            />
            <el-button type="primary" :icon="Promotion" :loading="loading" @click="ask">发送</el-button>
          </div>
        </div>
      </section>

      <aside class="ai-side">
        <section class="surface content-card ai-card">
          <div class="side-head">
            <h2>本地数据范围</h2>
            <el-icon><DataAnalysis /></el-icon>
          </div>
          <div class="db-grid">
            <div v-for="item in databaseItems" :key="item.label">
              <span>{{ item.label }}</span>
              <strong>{{ item.value }}</strong>
            </div>
          </div>
        </section>

        <section class="surface content-card ai-card">
          <div class="side-head">
            <h2>命中依据</h2>
            <el-icon><DocumentChecked /></el-icon>
          </div>
          <el-empty v-if="!lastSources.length" description="提问后显示本地数据依据" />
          <div v-else class="source-list">
            <button v-for="source in lastSources" :key="`${source.resource}-${source.title}`" type="button" @click="goRoute(source.route)">
              <span>{{ source.resourceLabel }}</span>
              <strong>{{ source.title }}</strong>
              <small>{{ source.description || '点击查看对应数据' }}</small>
            </button>
          </div>
        </section>

        <section class="surface content-card ai-card">
          <div class="side-head">
            <h2>继续追问</h2>
            <el-icon><ChatDotRound /></el-icon>
          </div>
          <div class="suggestion-list">
            <button v-for="item in suggestions" :key="item" type="button" @click="askPreset(item)">
              {{ item }}
            </button>
          </div>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { ChatDotRound, DataAnalysis, Delete, DocumentChecked, Promotion } from '@element-plus/icons-vue';
import { api } from '../api/index.js';
import { useAuthStore } from '../stores/auth.js';

const HISTORY_KEY = 'mic_ai_chat_history';
const router = useRouter();
const auth = useAuthStore();
const question = ref('');
const scope = ref('all');
const loading = ref(false);
const chatBodyRef = ref();
const messages = ref(readHistory());
const lastAnswer = ref(messages.value.findLast?.((item) => item.answer)?.answer || null);

const promptChips = [
  '乙类药品可以报销吗？',
  '哪些特殊项目需要审批？',
  '住院三级医院起付标准是多少？',
  '查询最近已结算报销单'
];

const fallbackSuggestions = ['乙类药品进入报销时如何计算？', '查询待审批事项', '定点医疗机构如何影响报销？'];
const userInitial = computed(() => (auth.user?.name || '我').slice(0, 1));
const lastSources = computed(() => lastAnswer.value?.sources || []);
const suggestions = computed(() => lastAnswer.value?.suggestions?.length ? lastAnswer.value.suggestions : fallbackSuggestions);
const databaseItems = computed(() => {
  const database = lastAnswer.value?.database || {};
  return [
    { label: '药品目录', value: database.drugs ?? '-' },
    { label: '诊疗项目', value: database.diagnosisProjects ?? '-' },
    { label: '服务设施', value: database.serviceFacilities ?? '-' },
    { label: '待遇参数', value: database.benefitParams ?? '-' },
    { label: '参保人员', value: database.people ?? '-' },
    { label: '报销单据', value: database.reimbursements ?? '-' }
  ];
});

onMounted(() => {
  if (!messages.value.length) {
    messages.value.push({
      id: crypto.randomUUID(),
      role: 'assistant',
      content: '你好，我是医保业务助手。你可以问药品目录、诊疗项目、待遇参数、审批、参保人员、定点机构、中心报销和取消报销相关问题。',
      time: timeLabel()
    });
  }
  scrollToBottom();
});

async function askPreset(text) {
  question.value = text;
  await ask();
}

async function ask() {
  const text = question.value.trim();
  if (!text) {
    ElMessage.warning('请输入医保相关问题');
    return;
  }

  messages.value.push({
    id: crypto.randomUUID(),
    role: 'user',
    content: text,
    time: timeLabel()
  });
  question.value = '';
  loading.value = true;
  await scrollToBottom();

  try {
    const answer = await api.askAi({ question: text, scope: scope.value });
    lastAnswer.value = answer;
    messages.value.push({
      id: crypto.randomUUID(),
      role: 'assistant',
      content: answer.answer,
      answer,
      blocked: answer.allowed === false,
      time: timeLabel()
    });
    saveHistory();
  } finally {
    loading.value = false;
    await scrollToBottom();
  }
}

function goRoute(route) {
  if (!route) return;
  router.push(route);
}

function clearChat() {
  messages.value = [];
  lastAnswer.value = null;
  localStorage.removeItem(HISTORY_KEY);
  messages.value.push({
    id: crypto.randomUUID(),
    role: 'assistant',
    content: '会话已清空。请继续输入医保相关问题，我会优先从本地数据库查找依据。',
    time: timeLabel()
  });
}

function saveHistory() {
  localStorage.setItem(HISTORY_KEY, JSON.stringify(messages.value.slice(-16)));
}

function readHistory() {
  try {
    const parsed = JSON.parse(localStorage.getItem(HISTORY_KEY) || '[]');
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    localStorage.removeItem(HISTORY_KEY);
    return [];
  }
}

function percent(value) {
  return `${Math.round(Number(value || 0) * 100)}%`;
}

function timeLabel() {
  return new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' });
}

async function scrollToBottom() {
  await nextTick();
  if (chatBodyRef.value) chatBodyRef.value.scrollTop = chatBodyRef.value.scrollHeight;
}
</script>

<style scoped>
.ai-page {
  display: grid;
  gap: 22px;
}

.ai-toolbar,
.ai-layout,
.ai-model-strip,
.side-head,
.composer {
  display: flex;
  gap: 12px;
  align-items: center;
}

.ai-toolbar {
  flex-wrap: wrap;
  justify-content: flex-end;
}

.ai-layout {
  align-items: stretch;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 22px;
}

.ai-chat-card {
  display: grid;
  min-height: calc(100vh - 188px);
  grid-template-rows: auto minmax(360px, 1fr) auto;
  padding: 0;
  overflow: hidden;
}

.ai-model-strip {
  justify-content: space-between;
  padding: 18px 20px;
  border-bottom: 1px solid var(--line);
  background:
    linear-gradient(135deg, rgba(236, 248, 255, 0.9), rgba(255, 255, 255, 0.96)),
    repeating-linear-gradient(90deg, rgba(84, 184, 242, 0.08) 0 1px, transparent 1px 18px);
}

.ai-model-strip > div {
  display: grid;
  grid-template-columns: auto auto;
  gap: 3px 10px;
  align-items: center;
}

.ai-model-strip small {
  grid-column: 2;
  color: var(--muted);
}

.model-dot {
  grid-row: span 2;
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: #19bf75;
  box-shadow: 0 0 0 6px rgba(25, 191, 117, 0.12);
}

.chat-body {
  display: grid;
  align-content: start;
  gap: 16px;
  overflow-y: auto;
  padding: 22px;
  background: linear-gradient(180deg, rgba(248, 251, 255, 0.8), rgba(255, 255, 255, 0.92));
}

.chat-message {
  display: grid;
  grid-template-columns: 42px minmax(0, 1fr);
  gap: 12px;
  animation: message-in var(--motion-duration, 320ms) ease both;
}

.chat-message.user {
  grid-template-columns: minmax(0, 1fr) 42px;
}

.chat-message.user .message-avatar {
  order: 2;
  background: var(--brand-strong);
}

.chat-message.user .message-bubble {
  justify-self: end;
  background: linear-gradient(135deg, var(--brand), var(--brand-strong));
  color: #fff;
}

.message-avatar {
  display: grid;
  width: 42px;
  height: 42px;
  place-items: center;
  border-radius: 14px;
  background: var(--purple);
  color: #fff;
  font-weight: 800;
}

.message-bubble {
  max-width: 860px;
  padding: 14px 16px;
  border: 1px solid #e7edf7;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 14px 30px rgba(47, 72, 120, 0.08);
}

.message-bubble p {
  margin: 8px 0 0;
  white-space: pre-line;
  line-height: 1.8;
}

.message-meta,
.answer-meta,
.message-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.message-meta small,
.answer-meta {
  color: var(--muted);
  font-size: 12px;
}

.answer-meta {
  margin-top: 12px;
}

.message-actions {
  margin-top: 12px;
}

.blocked .message-bubble {
  border-color: rgba(242, 165, 43, 0.36);
  background: #fffaf0;
}

.typing-bubble {
  display: inline-flex;
  width: 88px;
  gap: 7px;
  align-items: center;
}

.typing-bubble span {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--brand);
  animation: typing 1s ease-in-out infinite;
}

.typing-bubble span:nth-child(2) {
  animation-delay: 0.14s;
}

.typing-bubble span:nth-child(3) {
  animation-delay: 0.28s;
}

.question-panel {
  display: grid;
  gap: 12px;
  padding: 16px 20px 20px;
  border-top: 1px solid var(--line);
  background: rgba(255, 255, 255, 0.96);
}

.prompt-chips,
.suggestion-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.prompt-chips button,
.suggestion-list button {
  border: 1px solid rgba(84, 184, 242, 0.26);
  border-radius: 999px;
  background: var(--brand-soft);
  color: var(--brand-strong);
  cursor: pointer;
  font-weight: 700;
}

.prompt-chips button {
  padding: 7px 12px;
}

.suggestion-list button {
  width: 100%;
  padding: 10px 12px;
  text-align: left;
}

.composer {
  align-items: flex-end;
}

.composer .el-button {
  height: 74px;
  padding-inline: 22px;
}

.ai-side {
  display: grid;
  gap: 18px;
  align-content: start;
}

.ai-card {
  padding: 18px;
}

.side-head {
  justify-content: space-between;
  margin-bottom: 14px;
}

.side-head h2 {
  margin: 0;
  font-size: 18px;
}

.db-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.db-grid div {
  padding: 12px;
  border-radius: 14px;
  background: #f8faff;
}

.db-grid span,
.source-list small {
  display: block;
  color: var(--muted);
  font-size: 12px;
}

.db-grid strong {
  display: block;
  margin-top: 6px;
  color: var(--purple);
  font-size: 20px;
}

.source-list {
  display: grid;
  gap: 10px;
}

.source-list button {
  display: grid;
  gap: 4px;
  padding: 12px;
  border: 1px solid #e7edf7;
  border-radius: 14px;
  background: #fff;
  color: var(--ink);
  text-align: left;
  cursor: pointer;
}

.source-list span {
  color: var(--brand-strong);
  font-size: 12px;
  font-weight: 800;
}

.source-list strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 1180px) {
  .ai-layout {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 760px) {
  .ai-toolbar,
  .composer,
  .composer .el-button {
    width: 100%;
  }

  .chat-message,
  .chat-message.user {
    grid-template-columns: 36px minmax(0, 1fr);
  }

  .chat-message.user .message-avatar {
    order: 0;
  }

  .chat-message.user .message-bubble {
    justify-self: stretch;
  }

  .message-avatar {
    width: 36px;
    height: 36px;
    border-radius: 12px;
  }

  .composer {
    display: grid;
  }

  .composer .el-button {
    height: 42px;
  }
}

@keyframes message-in {
  from {
    opacity: 0;
    transform: translateY(var(--motion-distance, 10px));
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes typing {
  0%,
  100% {
    opacity: 0.35;
    transform: translateY(0);
  }
  50% {
    opacity: 1;
    transform: translateY(-4px);
  }
}
</style>
