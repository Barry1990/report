<template>
  <div class="ai-page">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="ChatBI 自然语言问数" name="chatbi">
        <el-card shadow="never" class="ask-card">
          <div class="ask-row">
            <el-select v-model="selectedDatasourceId" size="large" style="width: 210px">
              <el-option v-for="ds in datasources" :key="ds.id" :label="ds.name" :value="ds.id" />
            </el-select>
            <el-input
              v-model="question"
              size="large"
              placeholder="输入自然语言问题，例如：按大区统计销售额和销量 / 查看各月销售趋势 / 统计各品类占比"
              @keyup.enter="askChatBi"
            />
            <el-button type="primary" size="large" :loading="biLoading" @click="askChatBi">智能问数</el-button>
          </div>
          <div class="quick-chips">
            <el-tag class="chip" @click="question = '按大区统计销售额和销量'; askChatBi()">按大区统计销售额</el-tag>
            <el-tag class="chip" @click="question = '查看各月销售趋势'; askChatBi()">各月销售趋势</el-tag>
            <el-tag class="chip" @click="question = '统计各品类销售额占比'; askChatBi()">各品类占比</el-tag>
            <el-tag class="chip" @click="question = '查询所有销售订单明细'; askChatBi()">订单明细</el-tag>
          </div>
        </el-card>

        <el-row :gutter="16" v-if="biResult" style="margin-top: 16px">
          <el-col :span="24" style="margin-bottom: 16px">
            <el-card shadow="never">
              <template #header><span>可复核只读 SQL</span></template>
              <pre class="sql-box">{{ biResult.sql }}</pre>
              <p class="explain">{{ biResult.explanation }}</p>
            </el-card>
          </el-col>
          <el-col :xs="24" :md="12" v-if="biResult.recommendedChartType !== 'table'">
            <el-card shadow="never">
              <template #header><span>智能推荐图表 ({{ biResult.recommendedChartType }})</span></template>
              <div style="height: 320px">
                <EChartRenderer :type="biResult.recommendedChartType" :rows="biResult.rows" />
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :md="biResult.recommendedChartType === 'table' ? 24 : 12">
            <el-card shadow="never">
              <template #header><span>查询结果表格 ({{ biResult.rows.length }} 行)</span></template>
              <el-table :data="biResult.rows" border max-height="320" size="small">
                <el-table-column v-for="col in biResult.columns" :key="col" :prop="col" :label="col" />
              </el-table>
            </el-card>
          </el-col>
        </el-row>
      </el-tab-pane>

      <el-tab-pane label="AI 一句话生成报表 / 大屏" name="generate">
        <el-card shadow="never">
          <el-form label-width="110px">
            <el-form-item label="生成目标">
              <el-radio-group v-model="genTarget">
                <el-radio-button value="report">复杂报表模板</el-radio-button>
                <el-radio-button value="dashboard">可视化大屏</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="绑定数据集">
              <el-select v-model="genDatasetId" style="width: 300px">
                <el-option v-for="ds in datasets" :key="ds.id" :label="ds.name" :value="ds.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="需求描述">
              <el-input v-model="genPrompt" type="textarea" :rows="3" placeholder="例如：生成2026年全国各区域销售业绩分析报表" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="genLoading" @click="runAiGenerate">立即生成并打开</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import EChartRenderer from '@/components/EChartRenderer.vue'
import { reportApi } from '@/api/report'

const router = useRouter()
const activeTab = ref('chatbi')
const datasources = ref<any[]>([])
const selectedDatasourceId = ref('LOCAL')
const question = ref('按大区统计销售额和销量')
const biLoading = ref(false)
const biResult = ref<any>(null)

const datasets = ref<any[]>([])
const genTarget = ref<'report' | 'dashboard'>('report')
const genDatasetId = ref('')
const genPrompt = ref('2026年各区域销售业绩汇总表')
const genLoading = ref(false)

async function askChatBi() {
  if (!question.value.trim()) return
  biLoading.value = true
  try {
    biResult.value = await reportApi.chatBi(question.value, selectedDatasourceId.value)
  } finally {
    biLoading.value = false
  }
}

async function runAiGenerate() {
  genLoading.value = true
  try {
    const ds = datasets.value.find(d => d.id === genDatasetId.value)
    const fields = (ds?.fields || []).map((f: any) => f.name)
    if (genTarget.value === 'report') {
      const tpl = await reportApi.aiGenerateReport(genPrompt.value, genDatasetId.value, fields)
      const saved = await reportApi.saveTemplate(tpl)
      ElMessage.success('AI 报表已生成')
      router.push(`/designer/${saved.id}`)
    } else {
      const dash = await reportApi.aiGenerateDashboard(genPrompt.value, genDatasetId.value, fields)
      await reportApi.saveDashboard(dash)
      ElMessage.success('AI 可视化大屏已生成')
      router.push('/dashboards')
    }
  } finally {
    genLoading.value = false
  }
}

onMounted(async () => {
  datasources.value = await reportApi.listDataSources()
  if (datasources.value.length > 0) selectedDatasourceId.value = datasources.value[0].id
  datasets.value = await reportApi.listDatasets()
  if (datasets.value.length > 0) genDatasetId.value = datasets.value[0].id
})
</script>

<style scoped>
.ai-page { padding: 20px; }
.ask-row { display: flex; gap: 10px; }
.quick-chips { margin-top: 12px; display: flex; gap: 8px; flex-wrap: wrap; }
.chip { cursor: pointer; }
.sql-box { background: #0f172a; color: #38bdf8; padding: 12px; border-radius: 6px; font-size: 13px; overflow-x: auto; margin: 0; }
.explain { margin: 8px 0 0; color: #64748b; font-size: 13px; }
</style>
