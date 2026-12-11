<template>
  <div class="page-wrap">
    <div class="page-header">
      <div>
        <h2>报表中心</h2>
        <p class="subtitle">管理复杂报表、套打模板与在线填报表单，支持一键预览与多格式导出</p>
      </div>
      <div class="actions">
        <el-button type="primary" icon="Plus" @click="router.push('/designer')">新建报表</el-button>
        <el-button type="success" icon="MagicStick" @click="router.push('/ai')">AI 一句话生成</el-button>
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
              <el-button size="small" type="primary" @click="router.push(`/preview/${tpl.id}`)">预览 / 导出</el-button>
              <el-button size="small" @click="router.push(`/designer/${tpl.id}`)">设计</el-button>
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

onMounted(load)
</script>

<style scoped>
.page-wrap { padding: 20px; }
.page-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 20px; }
.page-header h2 { margin: 0; font-size: 20px; color: #1e293b; }
.subtitle { margin: 4px 0 0; color: #64748b; font-size: 13px; }
.card-head { display: flex; justify-content: space-between; align-items: center; }
.card-head .title { font-weight: 600; color: #1e293b; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.card-body { font-size: 13px; color: #475569; line-height: 1.8; }
.card-actions { display: flex; justify-content: space-between; align-items: center; }
</style>
