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
            <el-button size="large" @click="showHistory = true">历史记录 ({{ sessions.length }})</el-button>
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

      <el-tab-pane label="AI 模型配置" name="config">
        <el-card shadow="never" style="max-width: 600px">
          <el-form label-width="110px">
            <el-form-item label="启用远程模型"><el-switch v-model="aiCfg.enabled" /></el-form-item>
            <el-form-item label="Base URL"><el-input v-model="aiCfg.baseUrl" placeholder="https://api.openai.com/v1" /></el-form-item>
            <el-form-item label="模型名称"><el-input v-model="aiCfg.model" placeholder="gpt-4o-mini / deepseek-chat" /></el-form-item>
            <el-form-item label="API Key"><el-input v-model="aiCfg.apiKey" type="password" show-password placeholder="留空保持不变，未配置则使用内置离线引擎" /></el-form-item>
            <el-form-item>
              <el-button type="primary" @click="saveAiConfig">保存配置</el-button>
              <el-tag style="margin-left: 12px" :type="aiCfg.hasApiKey ? 'success' : 'info'">
                {{ aiCfg.hasApiKey ? '已配置远程 Key' : '当前使用离线规则引擎' }}
              </el-tag>
            </el-form-item>
          </el-form>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- AI 历史会话抽屉 -->
    <el-drawer v-model="showHistory" title="ChatBI 历史问数记录 (持久化)" size="420px">
      <el-empty v-if="sessions.length === 0" description="暂无历史会话" />
      <el-card v-for="s in sessions" :key="s.id" shadow="hover" style="margin-bottom: 10px">
        <div style="display: flex; justify-content: space-between; align-items: center">
          <strong style="cursor: pointer; color: #2563eb" @click="restoreSession(s)">{{ s.title }}</strong>
          <el-button size="small" type="danger" link @click="removeSession(s.id)">删除</el-button>
        </div>
        <div style="font-size: 12px; color: #94a3b8; margin-top: 4px">{{ s.updated_at }}</div>
      </el-card>
    </el-drawer>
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
const aiCfg = ref({ enabled: true, baseUrl: 'https://api.openai.com/v1', model: 'gpt-4o-mini', apiKey: '', hasApiKey: false })
const sessions = ref<any[]>([])
const showHistory = ref(false)

async function saveAiConfig() {
  const res = await reportApi.updateAiConfig(aiCfg.value)
  aiCfg.value = { ...aiCfg.value, ...res, apiKey: '' }
  ElMessage.success('AI 模型配置已生效')
}

async function askChatBi() {
  if (!question.value.trim()) return
  biLoading.value = true
  try {
    biResult.value = await reportApi.chatBi(question.value, selectedDatasourceId.value)
    await reportApi.saveAiSession({
      sessionType: 'CHATBI',
      title: question.value,
      messages: [{ question: question.value, datasourceId: selectedDatasourceId.value, result: biResult.value }]
    })
    sessions.value = await reportApi.listAiSessions()
  } finally {
    biLoading.value = false
  }
}

function restoreSession(s: any) {
  try {
    const msgs = JSON.parse(s.messages_json || '[]')
    if (msgs.length > 0) {
      question.value = msgs[0].question || s.title
      if (msgs[0].datasourceId) selectedDatasourceId.value = msgs[0].datasourceId
      if (msgs[0].result) biResult.value = msgs[0].result
    }
  } catch {}
  showHistory.value = false
}

async function removeSession(id: string) {
  await reportApi.deleteAiSession(id)
  sessions.value = await reportApi.listAiSessions()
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
  const cfg = await reportApi.getAiConfig()
  if (cfg) aiCfg.value = { ...aiCfg.value, ...cfg }
  sessions.value = await reportApi.listAiSessions()
})
</script>

<style scoped>
.ai-page { padding: 24px 28px; min-height: 100vh; background: var(--bq-bg); }
.ask-card {
  background: linear-gradient(135deg, #ffffff 0%, #f0f9ff 100%);
  border: 1px solid #bae6fd !important;
}
.ask-row { display: flex; gap: 10px; }
.quick-chips { margin-top: 14px; display: flex; gap: 8px; flex-wrap: wrap; }
.chip { cursor: pointer; transition: transform 0.15s ease; }
.chip:hover { transform: translateY(-2px); }
.sql-box { background: #0b1120; color: #38bdf8; padding: 14px 16px; border-radius: 10px; font-size: 13px; font-family: 'JetBrains Mono', Consolas, monospace; overflow-x: auto; margin: 0; border: 1px solid #1e293b; }
.explain { margin: 10px 0 0; color: #475569; font-size: 13px; }
</style>
