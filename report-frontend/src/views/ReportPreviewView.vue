<template>
  <div class="preview-root">
    <div class="preview-bar no-print">
      <div class="bar-left">
        <el-button icon="ArrowLeft" size="small" @click="router.push('/reports')">返回</el-button>
        <span class="title">{{ rendered?.templateName || '报表预览' }}</span>
      </div>
      <div class="bar-right">
        <el-button size="small" icon="Printer" @click="printReport">一键打印</el-button>
        <el-button size="small" type="success" @click="exportAs('excel')">导出 Excel</el-button>
        <el-button size="small" type="danger" @click="exportAs('pdf')">导出 PDF</el-button>
        <el-button size="small" type="primary" @click="exportAs('word')">导出 Word</el-button>
        <el-button size="small" type="warning" @click="exportAs('png')">导出图片</el-button>
        <el-button v-if="fillEnabled" size="small" type="primary" @click="submitFillData">提交填报回写</el-button>
      </div>
    </div>

    <!-- 动态条件查询栏 -->
    <div v-if="queryParams.length > 0" class="query-bar no-print">
      <el-form inline size="small">
        <el-form-item v-for="qp in queryParams" :key="qp.name" :label="qp.label || qp.name">
          <el-date-picker v-if="qp.type === 'DATE'" v-model="queryValues[qp.name]" type="date" value-format="YYYY-MM-DD" />
          <el-input-number v-else-if="qp.type === 'NUMBER'" v-model="queryValues[qp.name]" />
          <el-input v-else v-model="queryValues[qp.name]" :placeholder="`输入${qp.label || qp.name}`" clearable />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="reloadReport">查询</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="sheet-stage" v-if="currentSheet">
      <div
        class="print-paper"
        :class="{ 'hide-bg-on-print': printCfg.hideBackgroundOnPrint !== false }"
        :style="{
          ...(currentSheet.backgroundImage ? { backgroundImage: `url(${currentSheet.backgroundImage})`, backgroundSize: 'contain', backgroundRepeat: 'no-repeat' } : {}),
          transform: `translate(${printCfg.offsetX || 0}mm, ${printCfg.offsetY || 0}mm)`
        }"
      >
        <table class="render-table">
          <tbody>
            <tr v-for="r in visibleRows" :key="r">
              <template v-for="c in usedCols" :key="c">
                <td
                  v-if="!isMergedHidden(r - 1, c - 1)"
                  :rowspan="getMergeSpan(r - 1, c - 1).rowspan"
                  :colspan="getMergeSpan(r - 1, c - 1).colspan"
                  :style="cellStyle(r - 1, c - 1)"
                  :class="['render-td', getCell(r - 1, c - 1)?.drillDown?.targetId ? 'drill-cell' : '']"
                  @click="onCellClick(getCell(r - 1, c - 1))"
                >
                  <template v-if="String(getCell(r - 1, c - 1)?.displayText || '').startsWith('CHART:')">
                    <div style="width: 340px; height: 220px">
                      <EChartRenderer
                        :type="parseInlineChart(getCell(r - 1, c - 1)?.displayText).type"
                        :title="parseInlineChart(getCell(r - 1, c - 1)?.displayText).title"
                        :rows="chartRowsCache[parseInlineChart(getCell(r - 1, c - 1)?.displayText).datasetId] || []"
                      />
                    </div>
                  </template>
                  <template v-else-if="getCell(r - 1, c - 1)?.barcode">
                    <img
                      :src="`/api/report/barcode?content=${encodeURIComponent(getCell(r - 1, c - 1)?.displayText || 'REPORT')}&type=${getCell(r - 1, c - 1)?.barcode?.type}`"
                      alt="barcode"
                      style="max-height: 70px"
                    />
                  </template>
                  <template v-else-if="getCell(r - 1, c - 1)?.fillField?.editable">
                    <el-input-number
                      v-if="getCell(r - 1, c - 1)?.fillField?.controlType === 'NUMBER'"
                      v-model="fillValues[`${r - 1}:${c - 1}`]"
                      size="small"
                      style="width: 100%"
                    />
                    <el-date-picker
                      v-else-if="getCell(r - 1, c - 1)?.fillField?.controlType === 'DATE'"
                      v-model="fillValues[`${r - 1}:${c - 1}`]"
                      type="date"
                      value-format="YYYY-MM-DD"
                      size="small"
                      style="width: 100%"
                    />
                    <el-input v-else v-model="fillValues[`${r - 1}:${c - 1}`]" size="small" />
                  </template>
                  <template v-else>
                    {{ getCell(r - 1, c - 1)?.displayText || '' }}
                  </template>
                </td>
              </template>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-if="usedRows > pageSize" class="pager-bar no-print">
        <el-pagination
          v-model:current-page="pageNo"
          v-model:page-size="pageSize"
          :page-sizes="[20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          :total="Math.max(0, usedRows - freezeRowCount)"
        />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import EChartRenderer from '@/components/EChartRenderer.vue'
import { reportApi } from '@/api/report'

const route = useRoute()
const router = useRouter()
const rendered = ref<any>(null)
const activeSheetIdx = ref(0)
const fillEnabled = ref(false)
const fillValues = reactive<Record<string, any>>({})
const queryParams = ref<any[]>([])
const queryValues = reactive<Record<string, any>>({})
const printCfg = ref<any>({ offsetX: 0, offsetY: 0, hideBackgroundOnPrint: true })
const pageNo = ref(1)
const pageSize = ref(50)
const chartRowsCache = reactive<Record<string, any[]>>({})

function parseInlineChart(raw: string) {
  try {
    return JSON.parse(raw.slice(6))
  } catch {
    return { type: 'bar', datasetId: '', title: '' }
  }
}

const freezeRowCount = computed(() => currentSheet.value?.freezeRow || 0)

const visibleRows = computed(() => {
  const total = usedRows.value
  const f = freezeRowCount.value
  if (total <= pageSize.value + f) {
    return Array.from({ length: total }, (_, i) => i + 1)
  }
  const headers = Array.from({ length: f }, (_, i) => i + 1)
  const start = f + 1 + (pageNo.value - 1) * pageSize.value
  const end = Math.min(total, start + pageSize.value - 1)
  const body = []
  for (let r = start; r <= end; r++) body.push(r)
  return [...headers, ...body]
})

const currentSheet = computed(() => rendered.value?.sheets?.[activeSheetIdx.value])

const cellMap = computed(() => {
  const m: Record<string, any> = {}
  for (const cell of currentSheet.value?.cells || []) {
    m[`${cell.row}:${cell.col}`] = cell
  }
  return m
})

const usedRows = computed(() => {
  let max = 0
  for (const c of currentSheet.value?.cells || []) max = Math.max(max, c.row + 1)
  return Math.max(1, max)
})

const usedCols = computed(() => {
  let max = 0
  for (const c of currentSheet.value?.cells || []) max = Math.max(max, c.col + 1)
  return Math.max(1, max)
})

function getCell(r: number, c: number) {
  return cellMap.value[`${r}:${c}`]
}

function cellStyle(r: number, c: number) {
  const cell = getCell(r, c)
  const s = cell?.style || {}
  const alert = cell?.triggeredAlert
  return {
    fontWeight: s.bold ? 'bold' : 'normal',
    fontStyle: s.italic ? 'italic' : 'normal',
    textAlign: s.align || 'left',
    color: alert?.color || s.color || '#1e293b',
    backgroundColor: alert?.backgroundColor || s.backgroundColor || '#ffffff',
    fontSize: `${s.fontSize || 13}px`
  }
}

function isMergedHidden(r: number, c: number) {
  return (currentSheet.value?.merges || []).some(
    (m: any) => r >= m.startRow && r <= m.endRow && c >= m.startCol && c <= m.endCol && !(r === m.startRow && c === m.startCol)
  )
}

function getMergeSpan(r: number, c: number) {
  const m = (currentSheet.value?.merges || []).find((m: any) => m.startRow === r && m.startCol === c)
  return m ? { rowspan: m.endRow - m.startRow + 1, colspan: m.endCol - m.startCol + 1 } : { rowspan: 1, colspan: 1 }
}

function printReport() {
  window.print()
}

async function exportAs(fmt: 'excel' | 'pdf' | 'word' | 'png') {
  if (!rendered.value) return
  await reportApi.exportReport(fmt, rendered.value, rendered.value.templateName || 'report')
}

function onCellClick(cell: any) {
  if (cell?.drillDown?.targetId) {
    router.push(`/preview/${cell.drillDown.targetId}`)
  }
}

async function reloadReport() {
  const id = route.params.id as string
  rendered.value = await reportApi.renderTemplate(id, queryValues)
  for (const s of rendered.value?.sheets || []) {
    for (const cell of s.cells || []) {
      const txt = String(cell.displayText || '')
      if (txt.startsWith('CHART:')) {
        const cfg = parseInlineChart(txt)
        if (cfg.datasetId && !chartRowsCache[cfg.datasetId]) {
          chartRowsCache[cfg.datasetId] = await reportApi.previewDataset(cfg.datasetId, queryValues)
        }
      }
    }
  }
}

async function resetQuery() {
  for (const k of Object.keys(queryValues)) delete queryValues[k]
  await reloadReport()
}

async function submitFillData() {
  const id = route.params.id as string
  const rowPayload: Record<string, any> = {}
  for (const cell of currentSheet.value?.cells || []) {
    if (cell.fillField?.editable) {
      const colName = cell.fillField.targetColumn || `${cell.row}_${cell.col}`
      rowPayload[colName] = fillValues[`${cell.row}:${cell.col}`]
    }
  }
  await reportApi.submitFill(id, [rowPayload])
  ElMessage.success('填报数据已回写数据库')
}

onMounted(async () => {
  const id = route.params.id as string
  const tpl = await reportApi.getTemplate(id)
  fillEnabled.value = !!tpl?.fillConfig?.enabled
  queryParams.value = tpl?.queryParams || []
  if (tpl?.printConfig) printCfg.value = tpl.printConfig
  await reloadReport()
})
</script>

<style scoped>
.preview-root { min-height: 100vh; display: flex; flex-direction: column; }
.preview-bar { display: flex; justify-content: space-between; align-items: center; padding: 12px 20px; background: #fff; border-bottom: 1px solid #e2e8f0; }
.bar-left { display: flex; align-items: center; gap: 12px; }
.bar-left .title { font-size: 16px; font-weight: 600; color: #0f172a; }
.bar-right { display: flex; gap: 8px; flex-wrap: wrap; }
.sheet-stage { padding: 24px; flex: 1; overflow: auto; }
.print-paper { background: #fff; padding: 24px; border-radius: 8px; box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06); overflow-x: auto; }
.render-table { width: 100%; border-collapse: collapse; }
.render-td { border: 1px solid #cbd5e1; padding: 8px 12px; min-width: 90px; }
.drill-cell { cursor: pointer; text-decoration: underline; color: #2563eb !important; }
.query-bar { padding: 12px 20px 0; background: #fff; border-bottom: 1px solid #e2e8f0; }
.pager-bar { margin-top: 14px; display: flex; justify-content: flex-end; }
@media (max-width: 768px) {
  .preview-bar { flex-direction: column; align-items: flex-start; gap: 10px; }
  .sheet-stage { padding: 10px; }
}
</style>
