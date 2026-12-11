<template>
  <div class="page-wrap">
    <div class="page-header">
      <div>
        <h2>报表中心</h2>
        <p class="subtitle">管理复杂报表、套打模板与在线填报表单，支持一键预览与多格式导出</p>
      </div>
      <div class="actions" style="display: flex; gap: 8px">
        <el-button type="primary" icon="Plus" @click="router.push('/designer')">新建报表</el-button>
        <el-button type="success" icon="MagicStick" @click="router.push('/ai')">AI 一句话生成</el-button>
        <el-upload :show-file-list="false" accept=".json" :before-upload="importJson">
          <el-button icon="Upload">导入模板 JSON</el-button>
        </el-upload>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :sm="12" :md="8" :lg="6" v-for="tpl in templates" :key="tpl.id" style="margin-bottom: 16px">
        <el-card shadow="hover" class="rpt-card">
          <template #header>
            <div class="card-head">
              <span class="title">{{ tpl.name }}</span>
              <el-tag size="small" type="info">{{ tpl.category || '默认分类' }}</el-tag>
            </div>
          </template>
          <div class="card-body">
            <div class="meta">编码：{{ tpl.code || tpl.id }}</div>
            <div class="meta">工作表数量：{{ tpl.sheets?.length || 1 }}</div>
            <div class="meta">填报模式：{{ tpl.fillConfig?.enabled ? '已开启' : '只读展示' }}</div>
          </div>
          <template #footer>
            <div class="card-actions">
              <el-button size="small" type="primary" @click="router.push(`/preview/${tpl.id}`)">预览</el-button>
              <el-button size="small" @click="router.push(`/designer/${tpl.id}`)">设计</el-button>
              <el-button size="small" link type="info" @click="openVersions(tpl)">版本</el-button>
              <el-button size="small" link type="success" @click="exportJson(tpl)">备份</el-button>
              <el-popconfirm title="确认删除该报表？" @confirm="remove(tpl.id!)">
                <template #reference>
                  <el-button size="small" type="danger" link>删除</el-button>
                </template>
              </el-popconfirm>
            </div>
          </template>
        </el-card>
      </el-col>
    </el-row>

    <el-empty v-if="!loading && templates.length === 0" description="暂无报表模板，点击右上角新建或 AI 生成" />

    <!-- 版本历史抽屉 -->
    <el-drawer v-model="versionDrawer" :title="`版本历史 - ${currentTpl?.name || ''}`" size="460px">
      <el-table :data="versions" border size="small">
        <el-table-column prop="version_no" label="版本号" width="80">
          <template #default="{ row }">v{{ row.version_no }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" />
        <el-table-column prop="created_at" label="保存时间" width="160" />
        <el-table-column label="操作" width="80">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="rollback(row.id)">回滚</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { reportApi, type ReportTemplate } from '@/api/report'

const router = useRouter()
const templates = ref<ReportTemplate[]>([])
const loading = ref(false)
const versionDrawer = ref(false)
const versions = ref<any[]>([])
const currentTpl = ref<ReportTemplate | null>(null)

async function load() {
  loading.value = true
  try {
    templates.value = await reportApi.listTemplates()
  } finally {
    loading.value = false
  }
}

async function remove(id: string) {
  await reportApi.deleteTemplate(id)
  ElMessage.success('已删除')
  await load()
}

function exportJson(tpl: ReportTemplate) {
  const blob = new Blob([JSON.stringify(tpl, null, 2)], { type: 'application/json' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `${tpl.name || tpl.id}.json`
  a.click()
  URL.revokeObjectURL(url)
}

async function importJson(file: File) {
  const text = await file.text()
  const tpl = JSON.parse(text)
  delete tpl.id
  await reportApi.saveTemplate(tpl)
  ElMessage.success('模板 JSON 导入成功')
  await load()
  return false
}

async function openVersions(tpl: ReportTemplate) {
  currentTpl.value = tpl
  versions.value = await reportApi.listTemplateVersions(tpl.id!)
  versionDrawer.value = true
}

async function rollback(versionId: string) {
  if (!currentTpl.value?.id) return
  await reportApi.rollbackTemplateVersion(currentTpl.value.id, versionId)
  ElMessage.success('已回滚到选定版本')
  versionDrawer.value = false
  await load()
}

onMounted(load)
</script>

<style scoped>
.page-wrap { padding: 24px 28px; }
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 24px;
  padding: 20px 24px;
  background: linear-gradient(135deg, #ffffff 0%, #eff6ff 100%);
  border: 1px solid #dbeafe;
  border-radius: 14px;
  box-shadow: var(--bq-shadow);
}
.page-header h2 { margin: 0; font-size: 22px; font-weight: 700; color: #0f172a; }
.subtitle { margin: 6px 0 0; color: #64748b; font-size: 13px; }
.rpt-card:hover {
  transform: translateY(-4px);
  box-shadow: var(--bq-shadow-hover) !important;
  border-color: #93c5fd !important;
}
.card-head { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.card-head .title { font-weight: 600; font-size: 15px; color: #0f172a; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.card-body { font-size: 13px; color: #475569; line-height: 2; }
.card-actions { display: flex; justify-content: space-between; align-items: center; }
</style>
