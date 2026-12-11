<template>
  <div class="ds-page">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="数据源管理 (30+ 兼容)" name="datasources">
        <div class="tab-bar">
          <el-button type="primary" icon="Plus" @click="openNewDs">新增数据源</el-button>
        </div>
        <el-table :data="datasources" border stripe>
          <el-table-column prop="name" label="数据源名称" />
          <el-table-column prop="type" label="类型" width="140">
            <template #default="{ row }">
              <el-tag>{{ row.type }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="databaseName" label="库名 / 实例" />
          <el-table-column prop="status" label="状态" width="100">
            <template #default="{ row }">
              <el-tag type="success">{{ row.status || 'ACTIVE' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="280">
            <template #default="{ row }">
              <el-button size="small" link type="success" @click="openTableBrowser(row)">库表浏览</el-button>
              <el-button size="small" link type="primary" @click="testExisting(row)">测试连接</el-button>
              <el-button size="small" link type="warning" @click="openEditDs(row)">编辑</el-button>
              <el-button size="small" link type="danger" @click="removeDs(row.id)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="数据集管理 (SQL / API / JSON / WS)" name="datasets">
        <div class="tab-bar" style="display: flex; gap: 10px">
          <el-button type="primary" icon="Plus" @click="openNewDataset">新增数据集</el-button>
          <el-upload
            action="/api/report/datasets/upload-file"
            :show-file-list="false"
            accept=".xlsx,.xls,.csv"
            :on-success="onUploadSuccess"
          >
            <el-button type="success" icon="Upload">上传 Excel / CSV 数据集</el-button>
          </el-upload>
        </div>
        <el-table :data="datasets" border stripe>
          <el-table-column prop="name" label="数据集名称" />
          <el-table-column prop="type" label="类型" width="120" />
          <el-table-column prop="datasourceId" label="所属数据源" width="160" />
          <el-table-column prop="content" label="查询语句 / 接口地址" show-overflow-tooltip />
          <el-table-column label="操作" width="220">
            <template #default="{ row }">
              <el-button size="small" link type="primary" @click="previewData(row.id)">预览数据</el-button>
              <el-button size="small" link type="warning" @click="openEditDataset(row)">编辑</el-button>
              <el-button size="small" link type="danger" @click="removeDataset(row.id)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 新增数据源弹窗 -->
    <el-dialog v-model="dsDialog" title="配置数据源" width="540px">
      <el-form :model="dsForm" label-width="100px" size="small">
        <el-form-item label="数据源类型">
          <el-select v-model="dsForm.type" filterable style="width: 100%" @change="onDialectChange">
            <el-option v-for="d in dialects" :key="d.type" :label="`${d.displayName} [${d.category}]`" :value="d.type" />
          </el-select>
        </el-form-item>
        <el-form-item label="名称"><el-input v-model="dsForm.name" /></el-form-item>
        <el-form-item label="主机"><el-input v-model="dsForm.host" placeholder="localhost" /></el-form-item>
        <el-form-item label="端口"><el-input-number v-model="dsForm.port" :min="0" /></el-form-item>
        <el-form-item label="数据库名"><el-input v-model="dsForm.databaseName" /></el-form-item>
        <el-form-item label="用户名"><el-input v-model="dsForm.username" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="dsForm.password" type="password" show-password /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="testForm">测试连通性</el-button>
        <el-button type="primary" @click="saveDs">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新增数据集弹窗 -->
    <el-dialog v-model="dsetDialog" title="配置数据集" width="600px">
      <el-form :model="dsetForm" label-width="100px" size="small">
        <el-form-item label="数据集名称"><el-input v-model="dsetForm.name" /></el-form-item>
        <el-form-item label="类型">
          <el-select v-model="dsetForm.type">
            <el-option label="SQL 查询" value="SQL" />
            <el-option label="HTTP / REST API" value="API" />
            <el-option label="静态 JSON" value="JSON" />
            <el-option label="WebSocket 实时流" value="WEBSOCKET" />
          </el-select>
        </el-form-item>
        <el-form-item label="数据源" v-if="dsetForm.type === 'SQL'">
          <el-select v-model="dsetForm.datasourceId">
            <el-option v-for="ds in datasources" :key="ds.id" :label="ds.name" :value="ds.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="内容 / SQL">
          <el-input v-model="dsetForm.content" type="textarea" :rows="5" placeholder="SELECT * FROM sales_order WHERE region = ${region}" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button type="primary" @click="saveDataset">保存</el-button>
      </template>
    </el-dialog>

    <!-- 数据预览弹窗 -->
    <el-dialog v-model="previewDialog" title="数据集预览" width="760px">
      <div style="display: flex; gap: 8px; margin-bottom: 10px">
        <el-input v-model="previewParamsJson" size="small" placeholder='参数 JSON，例如 {"region":"华东"}' />
        <el-button size="small" type="primary" @click="refreshPreview">带参查询</el-button>
      </div>
      <el-table :data="previewRows" border max-height="400">
        <el-table-column v-for="col in previewCols" :key="col" :prop="col" :label="col" />
      </el-table>
    </el-dialog>

    <!-- 库表浏览器抽屉 -->
    <el-drawer v-model="tableBrowserOpen" :title="`库表浏览 - ${browserDs?.name || ''}`" size="520px">
      <div style="margin-bottom: 10px; font-size: 13px; color: #64748b">点击任意表名可一键生成 SQL 数据集</div>
      <el-table :data="browserTables" border stripe max-height="600" size="small">
        <el-table-column prop="name" label="表名" />
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="createDatasetFromTable(row.name)">一键建数据集</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { reportApi } from '@/api/report'

const activeTab = ref('datasources')
const dialects = ref<any[]>([])
const datasources = ref<any[]>([])
const datasets = ref<any[]>([])
const dsDialog = ref(false)
const dsetDialog = ref(false)
const previewDialog = ref(false)
const previewRows = ref<any[]>([])
const previewDatasetId = ref('')
const previewParamsJson = ref('{}')
const tableBrowserOpen = ref(false)
const browserDs = ref<any>(null)
const browserTables = ref<Array<{ name: string }>>([])

const dsForm = reactive<any>({ name: '', type: 'MYSQL', host: 'localhost', port: 3306, databaseName: '', username: '', password: '' })
const dsetForm = reactive<any>({ name: '', type: 'SQL', datasourceId: 'LOCAL', content: '' })

const previewCols = computed(() => (previewRows.value[0] ? Object.keys(previewRows.value[0]) : []))

async function loadAll() {
  dialects.value = await reportApi.listDialects()
  datasources.value = await reportApi.listDataSources()
  datasets.value = await reportApi.listDatasets()
}

function openNewDs() {
  Object.assign(dsForm, { id: undefined, name: '', type: 'MYSQL', host: 'localhost', port: 3306, databaseName: '', username: '', password: '' })
  dsDialog.value = true
}

function openEditDs(row: any) {
  Object.assign(dsForm, { ...row })
  dsDialog.value = true
}

function onDialectChange(type: string) {
  const d = dialects.value.find(x => x.type === type)
  if (d) dsForm.port = d.defaultPort
}

async function testForm() {
  const res = await reportApi.testDataSource(dsForm)
  ElMessage[res.success ? 'success' : 'error'](res.message)
}

async function testExisting(row: any) {
  const res = await reportApi.testDataSource(row)
  ElMessage[res.success ? 'success' : 'error'](res.message)
}

async function saveDs() {
  await reportApi.saveDataSource(dsForm)
  dsDialog.value = false
  ElMessage.success('数据源已保存')
  await loadAll()
}

async function removeDs(id: string) {
  await reportApi.deleteDataSource(id)
  await loadAll()
}

function openNewDataset() {
  Object.assign(dsetForm, { id: undefined, name: '', type: 'SQL', datasourceId: datasources.value[0]?.id || 'LOCAL', content: '', fields: [] })
  dsetDialog.value = true
}

function openEditDataset(row: any) {
  Object.assign(dsetForm, { id: row.id, name: row.name, type: row.type, datasourceId: row.datasourceId, content: row.content, fields: [] })
  dsetDialog.value = true
}

async function saveDataset() {
  await reportApi.saveDataset(dsetForm)
  dsetDialog.value = false
  ElMessage.success('数据集已保存')
  await loadAll()
}

async function onUploadSuccess() {
  ElMessage.success('Excel / CSV 数据集已导入')
  await loadAll()
}

async function removeDataset(id: string) {
  await reportApi.deleteDataset(id)
  await loadAll()
}

async function previewData(id: string) {
  previewDatasetId.value = id
  previewParamsJson.value = '{}'
  previewRows.value = await reportApi.previewDataset(id, {})
  previewDialog.value = true
}

async function refreshPreview() {
  let params = {}
  try {
    params = JSON.parse(previewParamsJson.value || '{}')
  } catch {
    ElMessage.warning('参数 JSON 格式有误')
    return
  }
  previewRows.value = await reportApi.previewDataset(previewDatasetId.value, params)
}

async function openTableBrowser(ds: any) {
  browserDs.value = ds
  tableBrowserOpen.value = true
  const tables = await reportApi.listTables(ds.id)
  browserTables.value = (tables || []).map((t: string) => ({ name: t }))
}

function createDatasetFromTable(tableName: string) {
  tableBrowserOpen.value = false
  activeTab.value = 'datasets'
  Object.assign(dsetForm, {
    id: undefined,
    name: tableName,
    type: 'SQL',
    datasourceId: browserDs.value.id,
    content: `SELECT * FROM ${tableName} LIMIT 200`
  })
  dsetDialog.value = true
}

onMounted(loadAll)
</script>

<style scoped>
.ds-page { padding: 24px 28px; min-height: 100vh; background: var(--bq-bg); }
.ds-page :deep(.el-tabs) { background: #fff; padding: 18px 22px; border-radius: 14px; border: 1px solid var(--bq-border); box-shadow: var(--bq-shadow); }
.tab-bar { margin-bottom: 16px; }
</style>
