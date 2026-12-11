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
          <tr v-for="(r, idx) in (rows || []).slice(0, 8)" :key="idx">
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

const tableCols = computed(() => (props.rows?.[0] ? Object.keys(props.rows[0]).slice(0, 5) : []))

const dimKey = computed(() => {
  if (props.dimensionField) return props.dimensionField
  const first = props.rows?.[0]
  return first ? Object.keys(first)[0] : 'name'
})

const metricKey = computed(() => {
  if (props.metricField) return props.metricField
  const first = props.rows?.[0]
  if (!first) return 'value'
  const keys = Object.keys(first)
  return keys.length > 1 ? keys[1] : keys[0]
})

const kpiValue = computed(() => {
  if (!props.rows?.length) return '0'
  const sum = props.rows.reduce((acc, r) => acc + (Number(r[metricKey.value]) || 0), 0)
  return sum.toLocaleString()
})

function buildOption(): echarts.EChartsOption {
  const xData = (props.rows || []).map(r => r[dimKey.value])
  const yData = (props.rows || []).map(r => Number(r[metricKey.value]) || 0)
  const pieData = (props.rows || []).map(r => ({ name: String(r[dimKey.value]), value: Number(r[metricKey.value]) || 0 }))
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
          label: { show: true },
          data: pieData.map(d => ({ name: d.name, symbolSize: 28 })),
          links: pieData.slice(1).map((d, i) => ({ source: pieData[0].name, target: d.name }))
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
.kpi-val { font-size: 32px; font-weight: 700; color: #38bdf8; }
.dash-table-wrap { width: 100%; height: 100%; overflow: auto; }
.dash-mini-table { width: 100%; border-collapse: collapse; font-size: 12px; color: #cbd5e1; }
.dash-mini-table th, .dash-mini-table td { border-bottom: 1px solid #334155; padding: 6px 8px; text-align: left; }
.dash-mini-table th { color: #38bdf8; font-weight: 600; }
</style>
