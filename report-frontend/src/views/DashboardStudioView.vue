<template>
  <div class="dash-root">
    <div class="dash-toolbar">
      <div class="left">
        <el-select v-model="selectedId" size="small" style="width: 220px" @change="loadDashboard">
          <el-option v-for="d in dashboards" :key="d.id" :label="d.name" :value="d.id" />
        </el-select>
        <el-radio-group v-model="dashboard.layoutMode" size="small">
          <el-radio-button value="GRID">24列栅格看板</el-radio-button>
          <el-radio-button value="CANVAS">自由拖拽大屏</el-radio-button>
        </el-radio-group>
        <el-button size="small" type="primary" @click="save">保存大屏</el-button>
        <el-select v-model="refreshSeconds" size="small" style="width: 115px" @change="setupAutoRefresh">
          <el-option label="不自动刷新" :value="0" />
          <el-option label="10秒刷新" :value="10" />
          <el-option label="30秒刷新" :value="30" />
          <el-option label="60秒刷新" :value="60" />
        </el-select>
        <el-button size="small" @click="toggleFullscreen">全屏投屏</el-button>
      </div>
      <div class="right" style="display: flex; gap: 8px">
        <el-button size="small" type="warning" @click="load28Examples">生成 28 图表示例</el-button>
        <el-dropdown @command="addComponent">
          <el-button size="small" type="success">
            添加图表 (28+ 组件)<el-icon class="el-icon--right"><ArrowDown /></el-icon>
          </el-button>
          <template #dropdown>
            <el-dropdown-menu style="max-height: 360px; overflow-y: auto">
              <el-dropdown-item v-for="ct in chartCatalog" :key="ct.type" :command="ct">
                {{ ct.label }} ({{ ct.type }})
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </div>

    <div class="dash-body">
      <div
        ref="stageRef"
        class="dash-stage"
        :style="{ backgroundColor: dashboard.backgroundColor || '#0f172a' }"
      >
        <div v-if="activeFilter" class="linkage-banner">
          <span>联动筛选：{{ activeFilter }}</span>
          <el-button size="small" link type="primary" @click="clearFilter">清除联动</el-button>
        </div>

        <!-- 24 列栅格模式 -->
        <el-row v-if="dashboard.layoutMode === 'GRID'" :gutter="16">
          <el-col
            v-for="comp in dashboard.components"
            :key="comp.id"
            :span="comp.gridW || 12"
            style="margin-bottom: 16px"
          >
            <div class="comp-card" :class="{ active: activeComp?.id === comp.id }" @click="activeComp = comp">
              <div class="comp-header">
                <span>{{ comp.title }}</span>
                <el-button size="small" type="danger" link icon="Delete" @click.stop="removeComp(comp.id)" />
              </div>
              <div class="comp-chart" style="height: 280px">
                <EChartRenderer
                  :type="comp.type"
                  :title="comp.title"
                  :rows="getCompRows(comp)"
                  :dimension-field="comp.dimensionFields?.[0]"
                  :metric-field="comp.metricFields?.[0]"
                  :dark="true"
                  :theme-color="comp.echartsOption?.themeColor"
                  :show-legend="comp.echartsOption?.showLegend"
                  :show-label="comp.echartsOption?.showLabel"
                  @drill="onComponentDrill(comp, $event)"
                />
              </div>
            </div>
          </el-col>
        </el-row>

        <!-- 自由拖拽画布模式 -->
        <div v-else class="free-canvas">
          <div
            v-for="comp in dashboard.components"
            :key="comp.id"
            class="comp-card free-item"
            :class="{ active: activeComp?.id === comp.id }"
            :style="{ left: `${comp.x}px`, top: `${comp.y}px`, width: `${comp.w}px`, height: `${comp.h}px` }"
            @mousedown="startDrag(comp, $event)"
          >
            <div class="comp-header">
              <span>{{ comp.title }}</span>
              <el-button size="small" type="danger" link icon="Delete" @click.stop="removeComp(comp.id)" />
            </div>
            <div class="comp-chart" style="height: calc(100% - 36px)">
              <EChartRenderer
                :type="comp.type"
                :title="comp.title"
                :rows="getCompRows(comp)"
                :dimension-field="comp.dimensionFields?.[0]"
                :metric-field="comp.metricFields?.[0]"
                :dark="true"
                :theme-color="comp.echartsOption?.themeColor"
                :show-legend="comp.echartsOption?.showLegend"
                :show-label="comp.echartsOption?.showLabel"
                @drill="onComponentDrill(comp, $event)"
              />
            </div>
            <div class="resize-handle" @mousedown.stop="startResize(comp, $event)"></div>
          </div>
        </div>
      </div>

      <!-- 右侧组件属性面板 -->
      <div class="dash-props" v-if="activeComp">
        <div class="prop-title">组件属性</div>
        <el-form label-width="70px" size="small">
          <el-form-item label="标题">
            <el-input v-model="activeComp.title" />
          </el-form-item>
          <el-form-item label="图表类型">
            <el-select v-model="activeComp.type">
              <el-option v-for="ct in chartCatalog" :key="ct.type" :label="ct.label" :value="ct.type" />
            </el-select>
          </el-form-item>
          <el-form-item label="数据集">
            <el-select v-model="activeComp.datasetId" @change="onCompDatasetChange(activeComp)">
              <el-option v-for="ds in datasets" :key="ds.id" :label="ds.name" :value="ds.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="维度(X轴)">
            <el-select
              :model-value="activeComp.dimensionFields?.[0]"
              clearable
              placeholder="选择分类/X轴字段"
              @update:model-value="setCompField(activeComp, 'dimensionFields', $event)"
            >
              <el-option v-for="f in getDatasetFields(activeComp.datasetId)" :key="f.name" :label="f.label || f.name" :value="f.name" />
            </el-select>
          </el-form-item>
          <el-form-item label="指标(Y轴)">
            <el-select
              :model-value="activeComp.metricFields?.[0]"
              clearable
              placeholder="选择数值/Y轴字段"
              @update:model-value="setCompField(activeComp, 'metricFields', $event)"
            >
              <el-option v-for="f in getDatasetFields(activeComp.datasetId)" :key="f.name" :label="f.label || f.name" :value="f.name" />
            </el-select>
          </el-form-item>
          <el-form-item label="数据聚合">
            <el-select v-model="compAggregate" @change="setCompAggregate(activeComp, $event)">
              <el-option label="原始明细" value="NONE" />
              <el-option label="按维度计数 (COUNT)" value="COUNT" />
              <el-option label="按维度求和 (SUM)" value="SUM" />
              <el-option label="按维度均值 (AVG)" value="AVG" />
            </el-select>
          </el-form-item>
          <el-divider>样式与图例</el-divider>
          <el-form-item label="主题配色">
            <el-color-picker v-model="compThemeColor" @change="setCompOption('themeColor', $event)" />
          </el-form-item>
          <el-form-item label="显示图例">
            <el-switch v-model="compShowLegend" @change="setCompOption('showLegend', $event)" />
          </el-form-item>
          <el-form-item label="显示数值">
            <el-switch v-model="compShowLabel" @change="setCompOption('showLabel', $event)" />
          </el-form-item>
          <el-form-item label="栅格宽度" v-if="dashboard.layoutMode === 'GRID'">
            <el-slider v-model="activeComp.gridW" :min="4" :max="24" :step="2" />
          </el-form-item>
          <template v-else>
            <el-form-item label="宽度(px)"><el-input-number v-model="activeComp.w" :min="200" :step="20" /></el-form-item>
            <el-form-item label="高度(px)"><el-input-number v-model="activeComp.h" :min="150" :step="20" /></el-form-item>
          </template>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import EChartRenderer from '@/components/EChartRenderer.vue'
import { reportApi, type DashboardComponent, type DashboardConfig } from '@/api/report'

const chartCatalog = [
  { type: 'bar', label: '柱状图' },
  { type: 'horizontalBar', label: '条形图' },
  { type: 'stackedBar', label: '堆叠柱图' },
  { type: 'line', label: '折线图' },
  { type: 'smoothLine', label: '平滑折线图' },
  { type: 'area', label: '面积图' },
  { type: 'dualAxis', label: '双轴图' },
  { type: 'pie', label: '饼图' },
  { type: 'donut', label: '环形图' },
  { type: 'rose', label: '南丁格尔玫瑰图' },
  { type: 'radar', label: '雷达图' },
  { type: 'funnel', label: '漏斗图' },
  { type: 'gauge', label: '仪表盘' },
  { type: 'scatter', label: '散点图' },
  { type: 'bubble', label: '气泡图' },
  { type: 'heatmap', label: '热力图' },
  { type: 'treemap', label: '矩形树图' },
  { type: 'sunburst', label: '旭日图' },
  { type: 'sankey', label: '桑基图' },
  { type: 'candlestick', label: 'K线图' },
  { type: 'graph', label: '关系图' },
  { type: 'pictorialBar', label: '象形柱图' },
  { type: 'kpi', label: 'KPI 指标卡' },
  { type: 'progress', label: '进度条' },
  { type: 'boxplot', label: '箱线图' },
  { type: 'parallel', label: '平行坐标' },
  { type: 'themeRiver', label: '主题河流图' },
  { type: 'map', label: '区域地图' },
  { type: 'table', label: '数据表格' },
  { type: 'text', label: '文本标题框' },
  { type: 'clock', label: '实时数字时钟' }
]

const dashboards = ref<DashboardConfig[]>([])
const selectedId = ref('')
const datasets = ref<any[]>([])
const datasetCache = reactive<Record<string, any[]>>({})
const activeComp = ref<DashboardComponent | null>(null)
const activeFilter = ref('')
const stageRef = ref<HTMLElement | null>(null)
const compAggregate = ref('NONE')
const compThemeColor = ref('#38bdf8')
const compShowLegend = ref(true)
const compShowLabel = ref(false)
const refreshSeconds = ref(0)
let refreshTimer: any = null
const wsSockets: WebSocket[] = []

watch(activeComp, (c) => {
  compAggregate.value = c?.echartsOption?.aggregate || 'NONE'
  compThemeColor.value = c?.echartsOption?.themeColor || '#38bdf8'
  compShowLegend.value = c?.echartsOption?.showLegend ?? true
  compShowLabel.value = c?.echartsOption?.showLabel ?? false
})

const dashboard = reactive<DashboardConfig>({
  name: '新建可视化大屏',
  layoutMode: 'GRID',
  width: 1920,
  height: 1080,
  backgroundColor: '#0f172a',
  components: [],
  linkages: []
})

async function loadDatasetData(dsId?: string) {
  if (!dsId) return
  if (!datasetCache[dsId]) {
    datasetCache[dsId] = await reportApi.previewDataset(dsId, {})
  }
  const ds = datasets.value.find(d => d.id === dsId)
  const rows = datasetCache[dsId]
  if (ds && (!ds.fields || ds.fields.length === 0) && rows?.length > 0) {
    ds.fields = Object.keys(rows[0]).map(k => ({ name: k, label: k }))
  }
}

function getDatasetFields(dsId?: string) {
  if (!dsId) return []
  const ds = datasets.value.find(d => d.id === dsId)
  if (ds?.fields?.length) return ds.fields
  const rows = datasetCache[dsId]
  if (rows?.length > 0) return Object.keys(rows[0]).map(k => ({ name: k, label: k }))
  return []
}

async function onCompDatasetChange(comp: DashboardComponent) {
  await loadDatasetData(comp.datasetId)
  comp.dimensionFields = []
  comp.metricFields = []
}

function setCompField(comp: DashboardComponent, key: 'dimensionFields' | 'metricFields', val: string) {
  comp[key] = val ? [val] : []
}

function setCompAggregate(comp: DashboardComponent, val: string) {
  if (!comp.echartsOption) comp.echartsOption = {}
  comp.echartsOption.aggregate = val
}

function setCompOption(key: string, val: any) {
  if (!activeComp.value) return
  if (!activeComp.value.echartsOption) activeComp.value.echartsOption = {}
  activeComp.value.echartsOption[key] = val
}

function setupAutoRefresh() {
  if (refreshTimer) clearInterval(refreshTimer)
  if (refreshSeconds.value > 0) {
    refreshTimer = setInterval(async () => {
      for (const ds of datasets.value) {
        if (ds.type !== 'WEBSOCKET') {
          datasetCache[ds.id] = await reportApi.previewDataset(ds.id, {})
        }
      }
    }, refreshSeconds.value * 1000)
  }
}

function getCompRows(comp: DashboardComponent) {
  let rows = comp.datasetId ? (datasetCache[comp.datasetId] || []) : []
  if (activeFilter.value) {
    const filtered = rows.filter(r => Object.values(r).some(v => String(v) === activeFilter.value))
    if (filtered.length) rows = filtered
  }
  const agg = comp.echartsOption?.aggregate
  const dim = comp.dimensionFields?.[0]
  const metric = comp.metricFields?.[0]
  if (agg && agg !== 'NONE' && dim && rows.length > 0) {
    const groups = new Map<string, number[]>()
    for (const r of rows) {
      const k = String(r[dim] ?? '未知')
      if (!groups.has(k)) groups.set(k, [])
      groups.get(k)!.push(Number(metric ? r[metric] : 1) || 0)
    }
    const mKey = metric || 'value'
    return Array.from(groups.entries()).map(([k, vals]) => {
      let val = vals.length
      if (agg === 'SUM') val = vals.reduce((a, b) => a + b, 0)
      else if (agg === 'AVG') val = Math.round((vals.reduce((a, b) => a + b, 0) / vals.length) * 100) / 100
      return { [dim]: k, [mKey]: val }
    })
  }
  return rows
}

function onComponentDrill(comp: DashboardComponent, payload: { dimension: any }) {
  activeFilter.value = String(payload.dimension || '')
  ElMessage.info(`已触发组件联动：${activeFilter.value}`)
}

function clearFilter() {
  activeFilter.value = ''
}

function addComponent(ct: { type: string; label: string }) {
  const dsId = datasets.value[0]?.id
  const comp: DashboardComponent = {
    id: `comp-${Date.now()}`,
    title: ct.label,
    type: ct.type,
    x: 40 + (dashboard.components.length % 3) * 420,
    y: 40 + Math.floor(dashboard.components.length / 3) * 300,
    w: 400,
    h: 280,
    gridX: 0,
    gridY: 0,
    gridW: 8,
    gridH: 6,
    datasetId: dsId,
    dimensionFields: [],
    metricFields: []
  }
  dashboard.components.push(comp)
  activeComp.value = comp
  loadDatasetData(dsId)
}

function removeComp(id: string) {
  dashboard.components = dashboard.components.filter(c => c.id !== id)
  if (activeComp.value?.id === id) activeComp.value = null
}

function load28Examples() {
  const dsId = datasets.value[0]?.id || ''
  dashboard.layoutMode = 'GRID'
  dashboard.name = '28+ 图表全量示例模板库'
  dashboard.components = chartCatalog.map((ct, i) => ({
    id: `ex-${ct.type}-${i}`,
    title: `${String(i + 1).padStart(2, '0')}. ${ct.label}`,
    type: ct.type,
    x: 40 + (i % 3) * 420,
    y: 40 + Math.floor(i / 3) * 300,
    w: 400,
    h: 280,
    gridX: (i % 3) * 8,
    gridY: Math.floor(i / 3) * 6,
    gridW: 8,
    gridH: 6,
    datasetId: dsId,
    dimensionFields: [],
    metricFields: [],
    echartsOption: { showLegend: true }
  }))
  ElMessage.success('已生成全部 31 种图表/组件示例，可点击任意卡片查看配置')
}

function startDrag(comp: DashboardComponent, e: MouseEvent) {
  activeComp.value = comp
  const startX = e.clientX
  const startY = e.clientY
  const origX = comp.x
  const origY = comp.y
  const onMove = (me: MouseEvent) => {
    comp.x = Math.max(0, origX + me.clientX - startX)
    comp.y = Math.max(0, origY + me.clientY - startY)
  }
  const onUp = () => {
    window.removeEventListener('mousemove', onMove)
    window.removeEventListener('mouseup', onUp)
  }
  window.addEventListener('mousemove', onMove)
  window.addEventListener('mouseup', onUp)
}

function startResize(comp: DashboardComponent, e: MouseEvent) {
  activeComp.value = comp
  const startX = e.clientX
  const startY = e.clientY
  const origW = comp.w
  const origH = comp.h
  const onMove = (me: MouseEvent) => {
    comp.w = Math.max(220, origW + me.clientX - startX)
    comp.h = Math.max(160, origH + me.clientY - startY)
  }
  const onUp = () => {
    window.removeEventListener('mousemove', onMove)
    window.removeEventListener('mouseup', onUp)
  }
  window.addEventListener('mousemove', onMove)
  window.addEventListener('mouseup', onUp)
}

async function loadDashboard(id: string) {
  const dc = await reportApi.getDashboard(id)
  if (dc) {
    Object.assign(dashboard, dc)
    for (const c of dc.components) await loadDatasetData(c.datasetId)
  }
}

async function save() {
  const saved = await reportApi.saveDashboard(dashboard)
  Object.assign(dashboard, saved)
  ElMessage.success('大屏保存成功')
}

function toggleFullscreen() {
  stageRef.value?.requestFullscreen?.()
}

onMounted(async () => {
  datasets.value = await reportApi.listDatasets()
  for (const ds of datasets.value) {
    if (ds.type === 'WEBSOCKET' && ds.content) {
      try {
        const ws = new WebSocket(ds.content)
        ws.onmessage = (ev) => {
          try {
            const data = JSON.parse(ev.data)
            datasetCache[ds.id] = Array.isArray(data) ? data : [data]
          } catch {}
        }
        wsSockets.push(ws)
      } catch {}
    } else {
      await loadDatasetData(ds.id)
    }
  }
  dashboards.value = await reportApi.listDashboards()
  if (dashboards.value.length > 0) {
    selectedId.value = dashboards.value[0].id!
    await loadDashboard(selectedId.value)
  }
})

onBeforeUnmount(() => {
  if (refreshTimer) clearInterval(refreshTimer)
  wsSockets.forEach(s => s.close())
})
</script>

<style scoped>
.dash-root { display: flex; flex-direction: column; height: 100vh; background: #060d1f; }
.dash-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 18px;
  background: rgba(15, 23, 42, 0.92);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid rgba(56, 189, 248, 0.16);
}
.dash-toolbar .left { display: flex; gap: 10px; align-items: center; flex-wrap: wrap; }
.dash-body { flex: 1; display: flex; overflow: hidden; }
.dash-stage {
  flex: 1;
  padding: 20px;
  overflow: auto;
  position: relative;
  background-color: #060d1f !important;
  background-image:
    radial-gradient(circle at 20% 15%, rgba(37, 99, 235, 0.14), transparent 45%),
    radial-gradient(circle at 80% 80%, rgba(6, 182, 212, 0.12), transparent 45%),
    radial-gradient(rgba(148, 163, 184, 0.14) 1px, transparent 1px);
  background-size: 100% 100%, 100% 100%, 24px 24px;
}
.free-canvas { position: relative; min-width: 1400px; min-height: 900px; }
.free-item { position: absolute; cursor: move; }
.comp-card {
  background: rgba(15, 23, 42, 0.78);
  backdrop-filter: blur(12px);
  border: 1px solid rgba(56, 189, 248, 0.18);
  border-radius: 12px;
  padding: 14px;
  color: #f8fafc;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.32);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}
.comp-card:hover {
  border-color: rgba(56, 189, 248, 0.45);
}
.comp-card.active {
  border-color: #38bdf8;
  box-shadow: 0 0 0 1px #38bdf8, 0 0 24px rgba(56, 189, 248, 0.22);
}
.comp-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 10px;
  padding-bottom: 8px;
  border-bottom: 1px solid rgba(148, 163, 184, 0.12);
}
.comp-header span::before {
  content: '';
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #38bdf8;
  box-shadow: 0 0 8px #38bdf8;
  margin-right: 8px;
  vertical-align: middle;
}
.resize-handle { position: absolute; right: 4px; bottom: 4px; width: 12px; height: 12px; cursor: nwse-resize; border-right: 2px solid #38bdf8; border-bottom: 2px solid #38bdf8; border-radius: 0 0 4px 0; }
.dash-props { width: 270px; background: #fff; border-left: 1px solid #e2e8f0; padding: 16px; overflow-y: auto; }
.prop-title { font-weight: 700; font-size: 14px; margin-bottom: 14px; color: #0f172a; padding-bottom: 8px; border-bottom: 1px solid #e2e8f0; }
.linkage-banner { display: flex; align-items: center; gap: 12px; padding: 8px 14px; margin-bottom: 14px; background: rgba(56, 189, 248, 0.15); border: 1px solid #38bdf8; border-radius: 8px; color: #e0f2fe; font-size: 13px; }
</style>
