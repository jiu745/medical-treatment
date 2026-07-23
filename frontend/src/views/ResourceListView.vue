<template>
  <div>
    <div class="toolbar-card surface">
      <div>
        <h1 class="page-title">{{ config.title }}</h1>
        <p class="page-subtitle">{{ config.description }}</p>
      </div>
      <div class="toolbar-actions">
        <el-input v-model="keyword" :placeholder="config.keywordPlaceholder" clearable @keyup.enter="load">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button :icon="Refresh" @click="load">查询</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增</el-button>
        <el-button type="success" :icon="DocumentAdd" @click="openBatch">批量新增</el-button>
        <el-button :icon="Upload" @click="triggerExcelImport">导入Excel</el-button>
        <el-button :icon="Download" :loading="exporting" @click="exportCurrentRows">导出Excel</el-button>
      </div>
    </div>

    <input
      ref="excelInputRef"
      class="file-input"
      type="file"
      accept=".xlsx,.xls,.csv"
      @change="handleExcelFile"
    />

    <div v-if="activeGlobalFilters.length" class="global-filter-row">
      <span>当前顶部筛选</span>
      <el-tag
        v-for="item in activeGlobalFilters"
        :key="item.key"
        closable
        effect="light"
        @close="clearGlobalFilter(item.key)"
      >
        {{ item.label }}：{{ item.value }}
      </el-tag>
    </div>

    <div class="surface content-card">
      <div class="resource-assist-bar">
        <div class="resource-kpis">
          <span>总数 <strong>{{ total }}</strong></span>
          <span>本页 <strong>{{ rows.length }}</strong></span>
          <span>选中 <strong>{{ selectedRows.length }}</strong></span>
          <span>必填 <strong>{{ requiredFields.length }}</strong></span>
        </div>
        <div class="resource-rhythm" aria-label="资源数据状态">
          <span
            v-for="(meter, index) in resourceMeters"
            :key="meter.label"
            :class="['resource-meter', meter.tone]"
            :style="{ '--meter-width': `${meter.percent}%`, '--meter-index': index }"
          >
            <small>{{ meter.label }}</small>
            <strong>{{ meter.value }}</strong>
            <i />
          </span>
        </div>
        <div class="resource-tools">
          <el-radio-group v-model="tableSize" size="small">
            <el-radio-button label="large">宽松</el-radio-button>
            <el-radio-button label="default">标准</el-radio-button>
            <el-radio-button label="small">紧凑</el-radio-button>
          </el-radio-group>
          <el-input-number
            v-model="fieldLimit"
            size="small"
            controls-position="right"
            :min="Math.min(4, config.fields.length)"
            :max="config.fields.length"
          />
          <el-button :disabled="!selectedRows.length" @click="copySelectedRows">复制选中</el-button>
          <el-button :disabled="!selectedRows.length" @click="exportSelectedRows">导出选中</el-button>
          <el-popconfirm
            width="260"
            :title="`确认删除选中的 ${selectedRows.length} 条记录？`"
            confirm-button-text="删除"
            cancel-button-text="取消"
            @confirm="removeSelectedRows"
          >
            <template #reference>
              <el-button type="danger" :icon="Delete" :loading="batchDeleting" :disabled="!selectedRows.length">
                批量删除
              </el-button>
            </template>
          </el-popconfirm>
          <el-button @click="resetLocalFilters">重置筛选</el-button>
        </div>
      </div>

      <el-table
        v-loading="loading"
        :data="rows"
        :size="tableSize"
        height="calc(100vh - 350px)"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="46" fixed />
        <el-table-column type="index" width="58" fixed />
        <el-table-column
          v-for="field in visibleFields"
          :key="field.prop"
          :prop="field.prop"
          :label="field.label"
          :width="field.width"
          show-overflow-tooltip
        />
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-popconfirm title="确认删除这条记录？" @confirm="remove(row)">
              <template #reference>
                <el-button link type="danger">删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          background
          layout="total, sizes, prev, pager, next"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          @current-change="load"
          @size-change="load"
        />
      </div>
    </div>

    <el-drawer v-model="drawerVisible" :title="drawerTitle" :size="drawerSize" class="resource-drawer">
      <el-form ref="formRef" :model="form" class="resource-form" :class="{ 'resource-form--wide': config.formColumns === 2 }" label-width="150px">
        <el-form-item
          v-for="field in config.fields"
          :key="field.prop"
          :class="{ 'form-item-full': field.fullRow }"
          :label="field.label"
          :prop="field.prop"
          :rules="field.required ? [{ required: true, message: `请输入${field.label}`, trigger: 'blur' }] : []"
        >
          <el-select v-if="field.type === 'select'" v-model="form[field.prop]" :disabled="isFieldReadonly(field)" clearable filterable>
            <el-option
              v-for="option in field.options"
              :key="option.value ?? option"
              :label="option.label ?? option"
              :value="option.value ?? option"
            />
          </el-select>
          <el-radio-group v-else-if="field.type === 'radio'" v-model="form[field.prop]" :disabled="isFieldReadonly(field)">
            <el-radio
              v-for="option in field.options"
              :key="option.value ?? option"
              :label="option.value ?? option"
              :value="option.value ?? option"
            >
              {{ option.label ?? option }}
            </el-radio>
          </el-radio-group>
          <el-input-number v-else-if="field.type === 'number'" v-model="form[field.prop]" :disabled="isFieldReadonly(field)" :min="0" :precision="2" />
          <el-date-picker v-else-if="field.type === 'date'" v-model="form[field.prop]" :disabled="isFieldReadonly(field)" value-format="YYYY-MM-DD" type="date" />
          <el-input v-else v-model="form[field.prop]" :disabled="isFieldReadonly(field)" clearable />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="refillForm">重填</el-button>
        <el-button @click="drawerVisible = false">返回</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-drawer>

    <el-drawer v-model="batchVisible" :title="`批量新增${config.title}`" size="820px">
      <div class="batch-panel">
        <div class="batch-toolbar">
          <el-radio-group v-model="batchMode">
            <el-radio-button label="table">表格录入</el-radio-button>
            <el-radio-button label="paste">粘贴导入</el-radio-button>
          </el-radio-group>
          <div class="batch-toolbar__actions">
            <el-button v-if="batchMode === 'table'" :icon="CirclePlus" @click="addBatchRow">添加一行</el-button>
            <el-button v-if="batchMode === 'table'" @click="resetBatchRows">重置</el-button>
            <el-button :icon="Upload" @click="triggerExcelImport">导入Excel</el-button>
            <el-button :icon="Download" @click="exportBatchPreview">导出预览</el-button>
            <el-button plain @click="exportTemplate">下载模板</el-button>
            <el-button v-if="batchMode === 'paste'" type="primary" plain @click="parseBatchText">解析到表格</el-button>
          </div>
        </div>

        <el-alert
          title="支持逐行录入、Excel 导入，也支持粘贴 JSON 数组、CSV 或从 Excel 复制的表格内容。第一行可以写字段名或中文列名。"
          type="info"
          :closable="false"
          show-icon
        />

        <div class="batch-insights">
          <el-tag effect="light">有效 {{ validBatchRows.length }} 条</el-tag>
          <el-tag :type="missingRequiredCount ? 'warning' : 'success'" effect="light">必填缺失 {{ missingRequiredCount }} 条</el-tag>
          <el-tag :type="duplicateKeyCount ? 'danger' : 'success'" effect="light">主键重复 {{ duplicateKeyCount }} 条</el-tag>
        </div>

        <template v-if="batchMode === 'paste'">
          <el-input
            v-model="batchText"
            class="batch-textarea"
            type="textarea"
            :rows="14"
            resize="none"
            :placeholder="batchPlaceholder"
          />
        </template>

        <template v-else>
          <el-table :data="batchRows" class="batch-table" height="420">
            <el-table-column type="index" width="52" fixed />
            <el-table-column
              v-for="field in config.fields"
              :key="field.prop"
              :label="field.label"
              :min-width="field.width || 150"
            >
              <template #default="{ row }">
                <el-select v-if="field.type === 'select' || field.type === 'radio'" v-model="row[field.prop]" clearable filterable>
                  <el-option
                    v-for="option in field.options"
                    :key="option.value ?? option"
                    :label="option.label ?? option"
                    :value="option.value ?? option"
                  />
                </el-select>
                <el-input-number
                  v-else-if="field.type === 'number'"
                  v-model="row[field.prop]"
                  :min="0"
                  :precision="2"
                  controls-position="right"
                />
                <el-date-picker
                  v-else-if="field.type === 'date'"
                  v-model="row[field.prop]"
                  value-format="YYYY-MM-DD"
                  type="date"
                  placeholder="选择日期"
                />
                <el-input v-else v-model="row[field.prop]" clearable />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="86" fixed="right">
              <template #default="{ $index }">
                <el-button link type="danger" :icon="Delete" @click="removeBatchRow($index)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="batch-summary">
            已准备 {{ validBatchRows.length }} 条有效数据
            <span v-if="batchError">{{ batchError }}</span>
          </div>
        </template>
      </div>
      <template #footer>
        <el-button @click="batchVisible = false">取消</el-button>
        <el-button type="primary" :loading="batchSaving" @click="saveBatch">保存批量数据</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { useRoute, useRouter } from 'vue-router';
import { CirclePlus, Delete, DocumentAdd, Download, Plus, Refresh, Upload } from '@element-plus/icons-vue';
import { useResourceListView } from '../features/resources/useResourceListView.js';

const route = useRoute();
const router = useRouter();
const {
  activeGlobalFilters,
  addBatchRow,
  batchError,
  batchDeleting,
  batchMode,
  batchPlaceholder,
  batchRows,
  batchSaving,
  batchText,
  batchVisible,
  clearGlobalFilter,
  config,
  copySelectedRows,
  drawerTitle,
  drawerVisible,
  duplicateKeyCount,
  drawerSize,
  excelInputRef,
  exportBatchPreview,
  exportCurrentRows,
  exporting,
  exportSelectedRows,
  exportTemplate,
  fieldLimit,
  form,
  formRef,
  handleExcelFile,
  handleSelectionChange,
  keyword,
  isFieldReadonly,
  load,
  loading,
  missingRequiredCount,
  openBatch,
  openCreate,
  openEdit,
  page,
  pageSize,
  parseBatchText,
  remove,
  removeBatchRow,
  removeSelectedRows,
  refillForm,
  requiredFields,
  resourceMeters,
  resetBatchRows,
  resetLocalFilters,
  rows,
  save,
  saveBatch,
  saving,
  selectedRows,
  tableSize,
  total,
  validBatchRows,
  visibleFields
} = useResourceListView(route, router);
</script>

<style scoped>
.toolbar-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.toolbar-actions .el-input {
  width: 280px;
}

.file-input {
  display: none;
}

.global-filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin: -6px 0 14px;
  color: var(--muted);
  font-size: 13px;
}

.resource-assist-bar {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 12px;
  margin-bottom: 14px;
  padding: 12px;
  border: 1px solid #e8edf7;
  border-radius: 16px;
  background:
    linear-gradient(135deg, rgba(248, 250, 255, 0.98), rgba(255, 255, 255, 0.92)),
    repeating-linear-gradient(90deg, rgba(84, 184, 242, 0.08) 0 1px, transparent 1px 18px);
}

.resource-kpis,
.resource-tools {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.resource-kpis span {
  display: inline-flex;
  height: 30px;
  align-items: center;
  gap: 6px;
  padding: 0 10px;
  border-radius: 10px;
  background: #fff;
  color: var(--muted);
  font-size: 13px;
}

.resource-kpis strong {
  color: var(--purple);
  font-size: 16px;
}

.resource-rhythm {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}

.resource-meter {
  --meter-color: var(--brand);
  position: relative;
  display: grid;
  min-height: 58px;
  gap: 4px;
  overflow: hidden;
  padding: 10px 12px;
  border: 1px solid #e7edf7;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.82);
  animation: resource-meter-in calc(var(--motion-duration, 340ms) + 100ms) ease both;
  animation-delay: calc(var(--meter-index, 0) * 55ms);
  transition: transform var(--motion-duration, 280ms) ease, box-shadow var(--motion-duration, 280ms) ease;
}

.resource-meter:hover {
  transform: translateY(calc(var(--motion-depth, 1) * -2px));
  box-shadow: 0 14px 24px rgba(47, 72, 120, 0.1);
}

.resource-meter.blue {
  --meter-color: #1688f2;
}

.resource-meter.green {
  --meter-color: #19bf75;
}

.resource-meter.orange {
  --meter-color: #f2a52b;
}

.resource-meter.purple {
  --meter-color: #8a66dc;
}

.resource-meter small {
  color: var(--muted);
  font-size: 12px;
}

.resource-meter strong {
  color: var(--ink);
  font-size: 17px;
}

.resource-meter i {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 4px;
  border-radius: 999px;
  background: linear-gradient(90deg, var(--meter-color) var(--meter-width), rgba(229, 235, 246, 0.9) var(--meter-width));
  animation: meter-glow 2.2s ease-in-out infinite;
}

.resource-tools :deep(.el-input-number) {
  width: 92px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 18px;
}

.batch-panel {
  display: grid;
  gap: 14px;
}

.batch-toolbar,
.batch-toolbar__actions,
.batch-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
}

.batch-textarea {
  font-family: "JetBrains Mono", Consolas, monospace;
}

.batch-insights {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.batch-insights :deep(.el-tag) {
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.batch-insights :deep(.el-tag:hover) {
  transform: translateY(-2px);
  box-shadow: 0 10px 18px rgba(47, 72, 120, 0.1);
}

.batch-table :deep(.el-input),
.batch-table :deep(.el-select),
.batch-table :deep(.el-date-editor),
.batch-table :deep(.el-input-number) {
  width: 100%;
}

.batch-summary {
  justify-content: flex-start;
  color: var(--muted);
  font-size: 13px;
}

.batch-summary span {
  color: #ff5f6d;
}

.resource-form {
  display: grid;
  gap: 2px 18px;
}

.resource-form--wide {
  grid-template-columns: repeat(2, minmax(280px, 1fr));
}

.resource-form--wide .form-item-full {
  grid-column: 1 / -1;
}

.resource-form :deep(.el-select),
.resource-form :deep(.el-date-editor),
.resource-form :deep(.el-input-number) {
  width: 100%;
}

.resource-form :deep(.el-radio-group) {
  min-height: 32px;
  align-items: center;
}

:deep(.el-drawer__body) {
  padding-right: 28px;
}

:deep(.el-table__row) {
  transition: transform 0.18s ease, background 0.18s ease, box-shadow 0.18s ease;
}

:deep(.el-table__row:hover) {
  transform: translateX(calc(var(--motion-depth, 1) * 3px));
  box-shadow: inset 3px 0 0 var(--brand);
}

@keyframes meter-glow {
  0%,
  100% {
    filter: saturate(1);
  }
  50% {
    filter: saturate(1.45) brightness(1.05);
  }
}

@media (min-width: 1180px) {
  .resource-assist-bar {
    grid-template-columns: minmax(250px, auto) minmax(360px, 1fr) minmax(300px, auto);
    align-items: center;
  }
}

@media (max-width: 760px) {
  .toolbar-actions,
  .toolbar-actions .el-input,
  .toolbar-actions .el-button {
    width: 100%;
  }

  .resource-rhythm {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .resource-meter {
    animation-name: resource-meter-slide;
  }

  .resource-tools,
  .resource-tools .el-button,
  .resource-tools :deep(.el-radio-group) {
    width: 100%;
  }

  .resource-tools :deep(.el-input-number) {
    width: 100%;
  }

  .resource-form,
  .resource-form--wide {
    grid-template-columns: 1fr;
  }

  .resource-form :deep(.el-form-item__label) {
    width: 118px !important;
  }

  .batch-toolbar,
  .batch-toolbar__actions {
    align-items: stretch;
  }

  .batch-toolbar__actions .el-button {
    width: 100%;
  }
}

@keyframes resource-meter-in {
  from {
    opacity: 0;
    transform: translateY(var(--motion-distance, 10px));
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes resource-meter-slide {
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

