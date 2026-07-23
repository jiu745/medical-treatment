<template>
  <div>
    <div class="toolbar-card surface">
      <div>
        <h1 class="page-title">系统参数</h1>
        <p class="page-subtitle">参数.xls、数据库一览表.DOC 和数据.xls 的导入结果。</p>
      </div>
      <el-button type="primary" :loading="importing" @click="importSources">重新导入源文件</el-button>
    </div>

    <div class="surface content-card">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="参数字典" name="dict">
          <div class="dictionary-layout">
            <el-menu class="dict-menu" :default-active="activeCategory" @select="activeCategory = $event">
              <el-menu-item v-for="category in categories" :key="category" :index="category">{{ category }}</el-menu-item>
            </el-menu>
            <el-table :data="dictionaryMap[activeCategory] || []" height="520">
              <el-table-column prop="value" label="参数值" width="120" />
              <el-table-column prop="label" label="参数" min-width="240" />
            </el-table>
          </div>
        </el-tab-pane>
        <el-tab-pane label="数据库表结构" name="schema">
          <el-table :data="schema.tables" height="560">
            <el-table-column prop="name" label="表名" width="260" />
            <el-table-column prop="description" label="描述" width="210" />
            <el-table-column label="字段">
              <template #default="{ row }">
                <el-tag v-for="field in row.fields" :key="field" class="field-tag" effect="plain">{{ field }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
        <el-tab-pane label="导入概览" name="import">
          <div class="import-grid">
            <div v-for="item in overview" :key="item.label">
              <span>{{ item.label }}</span>
              <strong>{{ item.value }}</strong>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { ElMessage } from 'element-plus';
import { api } from '../api/index.js';

const activeTab = ref('dict');
const dictionaryMap = ref({});
const schema = ref({ tables: [], importedStrings: [] });
const dashboard = ref({ counts: {} });
const activeCategory = ref('');
const importing = ref(false);

const categories = computed(() => Object.keys(dictionaryMap.value));
const overview = computed(() => [
  { label: '参数字典类别', value: dashboard.value.counts.dictionaryTypes || 0 },
  { label: '参数字典条目', value: dashboard.value.counts.dictionaryItems || 0 },
  { label: '药品目录', value: dashboard.value.counts.drugs || 0 },
  { label: '诊疗项目', value: dashboard.value.counts.diagnosisProjects || 0 },
  { label: '服务设施', value: dashboard.value.counts.serviceFacilities || 0 },
  { label: 'DOC提取字段', value: schema.value.importedStrings?.length || 0 }
]);

async function load() {
  const [dicts, schemaData, dashboardData] = await Promise.all([
    api.dictionaries(),
    api.schema(),
    api.dashboard()
  ]);
  dictionaryMap.value = dicts;
  schema.value = schemaData;
  dashboard.value = dashboardData;
  activeCategory.value = categories.value[0] || '';
}

async function importSources() {
  importing.value = true;
  try {
    await api.importSources();
    await load();
    ElMessage.success('源文件已重新导入');
  } finally {
    importing.value = false;
  }
}

onMounted(load);
</script>

<style scoped>
.dictionary-layout {
  display: grid;
  grid-template-columns: 260px minmax(0, 1fr);
  gap: 18px;
}

.dict-menu {
  height: 560px;
  overflow: auto;
  border-right: 0;
  border-radius: 16px;
  background: #f8faff;
}

.field-tag {
  margin: 4px;
}

.import-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.import-grid div {
  padding: 22px;
  border-radius: 18px;
  background: #f8faff;
}

.import-grid span,
.import-grid strong {
  display: block;
}

.import-grid span {
  color: var(--muted);
}

.import-grid strong {
  margin-top: 10px;
  color: var(--purple);
  font-size: 28px;
}

@media (max-width: 960px) {
  .dictionary-layout,
  .import-grid {
    grid-template-columns: 1fr;
  }
}
</style>
