<template>
  <div class="chart-wrapper">
    <div v-if="type === 'kpi'" class="kpi-box">
      <div class="kpi-title">{{ title }}</div>
      <div class="kpi-val">{{ kpiValue }}</div>
    </div>
    <div v-else-if="type === 'progress'" class="kpi-box">
      <div class="kpi-title">{{ title }}</div>
      <el-progress :percentage="Math.min(100, Number(kpiValue) || 68)" :stroke-width="18" status="success" />
    </div>
    <div v-else-if="type === 'text' || type === 'clock'" class="kpi-box">
      <div class="kpi-title">{{ title }}</div>
      <div class="kpi-val" style="font-size: 22px">{{ type === 'clock' ? nowText : (title || '数据大屏看板') }}</div>
    </div>
    <div v-else-if="type === 'table'" class="dash-table-wrap">
      <table class="dash-mini-table">
        <thead>
          <tr><th v-for="col in tableCols" :key="col">{{ col }}</th></tr>
        </thead>
        <tbody>
          <tr v-for="(r, idx) in effectiveRows.slice(0, 8)" :key="idx">
            <td v-for="col in tableCols" :key="col">{{ r[col] }}</td>
          </tr>
        </tbody>
      </table>
    </div>
    <div v-else ref="chartEl" class="echarts-canvas"></div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'

const props = defineProps<{
  type: string
  title?: string
  rows: Array<Record<string, any>>
  dimensionField?: string
  metricField?: string
  dark?: boolean
  themeColor?: string
  showLegend?: boolean
  showLabel?: boolean
}>()

const emit = defineEmits<{
  (e: 'drill', payload: { dimension: any; row: Record<string, any> }): void
}>()

const chartEl = ref<HTMLElement | null>(null)
let instance: echarts.ECharts | null = null
const nowText = ref(new Date().toLocaleString())
let clockTimer: any = null

const defaultSampleRows: Array<Record<string, any>> = [
  { 维度: '华东', 数值: 684000 },
  { 维度: '华南', 数值: 541500 },
  { 维度: '华北', 数值: 480000 },
  { 维度: '西南', 数值: 360000 },
  { 维度: '西北', 数值: 245000 }
]

const effectiveRows = computed(() => (props.rows && props.rows.length > 0 ? props.rows : defaultSampleRows))

const tableCols = computed(() => (effectiveRows.value[0] ? Object.keys(effectiveRows.value[0]).slice(0, 5) : []))

const dimKey = computed(() => {
  if (props.dimensionField) return props.dimensionField
  const first = effectiveRows.value[0]
  return first ? Object.keys(first)[0] : '维度'
})

const metricKey = computed(() => {
  if (props.metricField) return props.metricField
  const first = effectiveRows.value[0]
  if (!first) return '数值'
  const keys = Object.keys(first)
  return keys.length > 1 ? keys[1] : keys[0]
})

const kpiValue = computed(() => {
  if (!effectiveRows.value.length) return '0'
  const sum = effectiveRows.value.reduce((acc, r) => acc + (Number(r[metricKey.value]) || 0), 0)
  return sum.toLocaleString()
})

function buildOption(): echarts.EChartsOption {
  const rows = effectiveRows.value
  const xData = rows.map(r => r[dimKey.value])
  const yData = rows.map(r => Number(r[metricKey.value]) || 0)
  const pieData = rows.map(r => ({ name: String(r[dimKey.value]), value: Number(r[metricKey.value]) || 0 }))
  const textColor = props.dark ? '#cbd5e1' : '#334155'

  const baseAxis = {
    axisLabel: { color: textColor },
    axisLine: { lineStyle: { color: props.dark ? '#334155' : '#cbd5e1' } }
  }

  switch (props.type) {
    case 'horizontalBar':
      return {
        tooltip: { trigger: 'axis' },
        xAxis: { type: 'value', ...baseAxis },
        yAxis: { type: 'category', data: xData, ...baseAxis },
        series: [{ type: 'bar', data: yData, itemStyle: { color: '#38bdf8', borderRadius: [0, 4, 4, 0] } }]
      }
    case 'stackedBar':
      return {
        tooltip: { trigger: 'axis' },
        xAxis: { type: 'category', data: xData, ...baseAxis },
        yAxis: { type: 'value', ...baseAxis },
        series: [
          { name: '本期', type: 'bar', stack: 'total', data: yData, itemStyle: { color: '#3b82f6' } },
          { name: '基期', type: 'bar', stack: 'total', data: yData.map(v => Math.round(v * 0.7)), itemStyle: { color: '#10b981' } }
        ]
      }
    case 'line':
    case 'smoothLine':
      return {
        tooltip: { trigger: 'axis' },
        xAxis: { type: 'category', data: xData, ...baseAxis },
        yAxis: { type: 'value', ...baseAxis },
        series: [{ type: 'line', smooth: props.type === 'smoothLine', data: yData, itemStyle: { color: '#38bdf8' } }]
      }
    case 'area':
      return {
        tooltip: { trigger: 'axis' },
        xAxis: { type: 'category', data: xData, ...baseAxis },
        yAxis: { type: 'value', ...baseAxis },
        series: [{ type: 'line', smooth: true, areaStyle: { opacity: 0.35 }, data: yData, itemStyle: { color: '#818cf8' } }]
      }
    case 'dualAxis':
      return {
        tooltip: { trigger: 'axis' },
        xAxis: { type: 'category', data: xData, ...baseAxis },
        yAxis: [{ type: 'value', ...baseAxis }, { type: 'value', ...baseAxis }],
        series: [
          { name: metricKey.value, type: 'bar', data: yData, itemStyle: { color: '#38bdf8' } },
          { name: '趋势', type: 'line', yAxisIndex: 1, data: yData.map(v => Math.round(v * 0.85)), itemStyle: { color: '#f59e0b' } }
        ]
      }
    case 'pie':
    case 'donut':
    case 'rose':
      return {
        tooltip: { trigger: 'item' },
        legend: { bottom: 0, textStyle: { color: textColor } },
        series: [{
          type: 'pie',
          radius: props.type === 'donut' ? ['42%', '70%'] : props.type === 'rose' ? ['20%', '72%'] : '65%',
          roseType: props.type === 'rose' ? 'area' : undefined,
          data: pieData,
          label: { color: textColor }
        }]
      }
    case 'radar':
      return {
        tooltip: {},
        radar: {
          indicator: xData.slice(0, 6).map((name, i) => ({ name: String(name), max: Math.max(...yData, 100) }))
        },
        series: [{ type: 'radar', data: [{ value: yData.slice(0, 6), name: props.title || '指标' }] }]
      }
    case 'funnel':
      return {
        tooltip: { trigger: 'item' },
        series: [{ type: 'funnel', left: '12%', width: '76%', data: pieData }]
      }
    case 'gauge':
      return {
        series: [{
          type: 'gauge',
          progress: { show: true },
          detail: { valueAnimation: true, formatter: '{value}%', color: textColor },
          data: [{ value: Math.min(100, Math.round((yData[0] || 75) % 100 || 75)), name: props.title || '达成率' }]
        }]
      }
    case 'scatter':
    case 'bubble':
      return {
        tooltip: { trigger: 'item' },
        xAxis: { type: 'category', data: xData, ...baseAxis },
        yAxis: { type: 'value', ...baseAxis },
        series: [{ type: 'scatter', symbolSize: props.type === 'bubble' ? 22 : 12, data: yData, itemStyle: { color: '#f43f5e' } }]
      }
    case 'treemap':
      return { tooltip: {}, series: [{ type: 'treemap', data: pieData }] }
    case 'sunburst':
      return { tooltip: {}, series: [{ type: 'sunburst', data: pieData, radius: [0, '85%'] }] }
    case 'heatmap':
      return {
        tooltip: {},
        xAxis: { type: 'category', data: xData, ...baseAxis },
        yAxis: { type: 'category', data: ['数值'], ...baseAxis },
        visualMap: { min: 0, max: Math.max(...yData, 100), show: false },
        series: [{ type: 'heatmap', data: yData.map((v, i) => [i, 0, v]) }]
      }
    case 'pictorialBar':
      return {
        tooltip: {},
        xAxis: { type: 'category', data: xData, ...baseAxis },
        yAxis: { type: 'value', ...baseAxis },
        series: [{ type: 'pictorialBar', symbol: 'roundRect', symbolRepeat: true, data: yData, itemStyle: { color: '#22d3ee' } }]
      }
    case 'candlestick':
      return {
        xAxis: { data: xData, ...baseAxis },
        yAxis: { ...baseAxis },
        series: [{ type: 'candlestick', data: yData.map(v => [v * 0.9, v, v * 0.85, v * 1.1]) }]
      }
    case 'sankey':
      return {
        series: [{
          type: 'sankey',
          data: [{ name: '总计' }, ...xData.map(n => ({ name: String(n) }))],
          links: pieData.map(d => ({ source: '总计', target: d.name, value: Math.max(1, d.value) }))
        }]
      }
    case 'graph':
      return {
        series: [{
          type: 'graph',
          layout: 'circular',
          roam: true,
          label: { show: true, color: textColor },
          data: pieData.map(d => ({ name: d.name, symbolSize: 32 })),
          links: pieData.slice(1).map(d => ({ source: pieData[0].name, target: d.name }))
        }]
      }
    case 'boxplot':
      return {
        tooltip: { trigger: 'item' },
        xAxis: { type: 'category', data: xData, ...baseAxis },
        yAxis: { type: 'value', ...baseAxis },
        series: [{
          type: 'boxplot',
          data: yData.map(v => [v * 0.6, v * 0.8, v, v * 1.15, v * 1.35])
        }]
      }
    case 'parallel':
      return {
        parallelAxis: [
          { dim: 0, name: '销量' },
          { dim: 1, name: '销售额' },
          { dim: 2, name: '利润率' }
        ],
        series: [{
          type: 'parallel',
          lineStyle: { width: 2, color: '#38bdf8' },
          data: yData.map((v, i) => [Math.round(v / 5000), v, 15 + (i % 5) * 4])
        }]
      }
    case 'themeRiver':
      return {
        tooltip: { trigger: 'axis' },
        singleAxis: { type: 'time' },
        series: [{
          type: 'themeRiver',
          label: { color: textColor },
          data: rows.flatMap((r, i) => [
            [`2026/01/0${(i % 9) + 1}`, Number(r[metricKey.value]) || 100, String(r[dimKey.value])],
            [`2026/02/0${(i % 9) + 1}`, Math.round((Number(r[metricKey.value]) || 100) * 1.2), String(r[dimKey.value])]
          ])
        }]
      }
    case 'map':
      return {
        tooltip: { trigger: 'item' },
        xAxis: { type: 'category', data: xData, ...baseAxis },
        yAxis: { type: 'value', ...baseAxis },
        series: [{
          name: '区域分布',
          type: 'effectScatter',
          symbolSize: (val: any) => Math.max(14, Math.min(42, (Number(val) || 1) / 20000)),
          data: yData,
          itemStyle: { color: '#22d3ee' }
        }]
      }
    default:
      return {
        tooltip: { trigger: 'axis' },
        xAxis: { type: 'category', data: xData, ...baseAxis },
        yAxis: { type: 'value', ...baseAxis },
        series: [{ type: 'bar', data: yData, itemStyle: { color: '#3b82f6', borderRadius: [4, 4, 0, 0] } }]
      }
  }
}

function renderChart() {
  if (!chartEl.value) return
  if (!instance) {
    instance = echarts.init(chartEl.value)
    instance.on('click', (params: any) => {
      const row = props.rows?.[params.dataIndex] || {}
      emit('drill', { dimension: params.name, row })
    })
  }
  instance.setOption(buildOption(), true)
  if (props.themeColor || props.showLegend !== undefined || props.showLabel !== undefined) {
    const patch: any = {}
    if (props.themeColor) patch.color = [props.themeColor, '#10b981', '#f59e0b', '#f43f5e', '#8b5cf6']
    if (props.showLegend !== undefined) patch.legend = { show: props.showLegend, bottom: 0, textStyle: { color: props.dark ? '#cbd5e1' : '#334155' } }
    if (props.showLabel !== undefined) patch.series = [{ label: { show: props.showLabel, color: props.dark ? '#e2e8f0' : '#334155' } }]
    instance.setOption(patch)
  }
}

watch(() => [props.type, props.rows, props.dimensionField, props.metricField, props.dark, props.themeColor, props.showLegend, props.showLabel], renderChart, { deep: true })

onMounted(() => {
  renderChart()
  window.addEventListener('resize', () => instance?.resize())
  clockTimer = setInterval(() => { nowText.value = new Date().toLocaleString() }, 1000)
})

onBeforeUnmount(() => {
  if (clockTimer) clearInterval(clockTimer)
  instance?.dispose()
})
</script>

<style scoped>
.chart-wrapper { width: 100%; height: 100%; display: flex; flex-direction: column; }
.echarts-canvas { width: 100%; height: 100%; min-height: 180px; }
.kpi-box { display: flex; flex-direction: column; justify-content: center; height: 100%; padding: 12px; }
.kpi-title { font-size: 13px; color: #94a3b8; margin-bottom: 8px; }
.kpi-val {
  font-size: 34px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
  background: linear-gradient(90deg, #38bdf8, #818cf8);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
}
.dash-table-wrap { width: 100%; height: 100%; overflow: auto; }
.dash-mini-table { width: 100%; border-collapse: collapse; font-size: 12px; color: #cbd5e1; }
.dash-mini-table th, .dash-mini-table td { border-bottom: 1px solid #334155; padding: 6px 8px; text-align: left; }
.dash-mini-table th { color: #38bdf8; font-weight: 600; }
</style>
