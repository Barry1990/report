<template>
  <div class="designer-root">
    <!-- 顶部工具栏 -->
    <div class="toolbar">
      <div class="tb-left">
        <el-input v-model="template.name" size="small" style="width: 220px" placeholder="报表名称" />
        <el-button size="small" type="primary" icon="Check" @click="saveTemplate">保存</el-button>
        <el-button size="small" type="success" icon="View" @click="previewInline">预览</el-button>
        <el-divider direction="vertical" />
        <el-button size="small" @click="undo" :disabled="historyIdx <= 0">撤销</el-button>
        <el-button size="small" @click="redo" :disabled="historyIdx >= history.length - 1">重做</el-button>
        <el-divider direction="vertical" />
        <el-button size="small" :type="currentCell?.style?.bold ? 'primary' : 'default'" @click="toggleStyle('bold')">B</el-button>
        <el-button size="small" :type="currentCell?.style?.italic ? 'primary' : 'default'" @click="toggleStyle('italic')">I</el-button>
        <el-button size="small" :type="currentCell?.style?.underline ? 'primary' : 'default'" @click="toggleStyle('underline')">U</el-button>
        <el-select v-model="fontSizeModel" size="small" style="width: 68px" @change="setFontSize">
          <el-option v-for="sz in [10, 12, 14, 16, 18, 22]" :key="sz" :label="`${sz}px`" :value="sz" />
        </el-select>
        <el-select v-model="alignModel" size="small" style="width: 82px" @change="setAlign">
          <el-option label="左对齐" value="left" />
          <el-option label="居中" value="center" />
          <el-option label="右对齐" value="right" />
        </el-select>
        <span style="font-size: 11px; color: #64748b">字/底:</span>
        <el-color-picker v-model="textColorModel" size="small" @change="setTextColor" />
        <el-color-picker v-model="bgColorModel" size="small" @change="setBgColor" />
        <el-divider direction="vertical" />
        <el-button size="small" @click="mergeSelected">合并</el-button>
        <el-button size="small" @click="unmergeSelected">拆分</el-button>
        <el-button size="small" @click="freezeHere">冻结</el-button>
        <el-button size="small" @click="showQueryDialog = true">查询条件</el-button>
        <el-button size="small" @click="showFillDialog = true">填报配置</el-button>
        <el-button size="small" @click="showChartDialog = true">插入图表</el-button>
        <el-button size="small" @click="showPrintDialog = true">套打/偏移</el-button>
      </div>
      <div class="tb-right">
        <el-button size="small" type="warning" icon="MagicStick" @click="showAiDrawer = true">AI 对话修改</el-button>
      </div>
    </div>

    <!-- 公式编辑栏 -->
    <div class="formula-bar">
      <el-tag size="small" type="info" class="coord-tag">{{ cellCoordLabel }}</el-tag>
      <span class="fx-label">fx</span>
      <el-input
        v-model="formulaInput"
        size="small"
        placeholder="输入文本、公式 (=SUM(E3:E11) / =SUMIFS(...) / =VLOOKUP(...) / =IF(...)) 或数据集表达式 (#{ds.field})"
        @change="applyFormulaInput"
      />
    </div>

    <!-- 主体工作区 -->
    <div class="workspace">
      <!-- 左侧数据集树 -->
      <div class="left-panel">
        <div class="panel-title">数据集字段 (拖拽到单元格)</div>
        <el-collapse v-model="activeDatasets">
          <el-collapse-item v-for="ds in datasets" :key="ds.id" :title="ds.name" :name="ds.id">
            <div
              v-for="f in ds.fields"
              :key="f.name"
              class="field-chip"
              draggable="true"
              @dragstart="onDragField($event, ds.id, f.name)"
              @dblclick="bindFieldToSelected(ds.id, f.name)"
            >
              <el-icon><DocumentCopy /></el-icon>
              <span>{{ f.label || f.name }}</span>
              <el-tag size="small" type="info">{{ f.dataType }}</el-tag>
            </div>
          </el-collapse-item>
        </el-collapse>
      </div>

      <!-- 中央类 Excel 画布 -->
      <div class="canvas-panel">
        <div
          ref="sheetContainerRef"
          class="sheet-container"
          :style="activeSheet.backgroundImage ? { backgroundImage: `url(${activeSheet.backgroundImage})`, backgroundSize: 'contain', backgroundRepeat: 'no-repeat' } : {}"
          @scroll="onSheetScroll"
        >
          <table class="excel-table">
            <thead>
              <tr>
                <th class="corner-th"></th>
                <th
                  v-for="c in activeSheet.colCount"
                  :key="c"
                  class="col-th"
                  :style="{ width: `${activeSheet.colWidths[c - 1] || 110}px` }"
                >
                  {{ colLabel(c - 1) }}
                  <span class="col-resizer" @mousedown.stop="startColResize(c - 1, $event)"></span>
                </th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="r in activeSheet.rowCount"
                :key="r"
                :style="{ height: `${activeSheet.rowHeights[r - 1] || 28}px` }"
              >
                <td class="row-th">
                  {{ r }}
                  <span class="row-resizer" @mousedown.stop="startRowResize(r - 1, $event)"></span>
                </td>
                <template v-for="c in activeSheet.colCount" :key="c">
                  <td
                    v-if="!isMergedHidden(r - 1, c - 1)"
                    :rowspan="getMergeSpan(r - 1, c - 1).rowspan"
                    :colspan="getMergeSpan(r - 1, c - 1).colspan"
                    :class="[
                      'excel-cell',
                      isSelected(r - 1, c - 1) ? 'is-selected' : '',
                      (r - 1) < activeSheet.freezeRow ? 'is-frozen-row' : ''
                    ]"
                    :style="cellInlineStyle(r - 1, c - 1)"
                    @mousedown="selectCell(r - 1, c - 1, $event)"
                    @contextmenu.prevent="openContextMenu(r - 1, c - 1, $event)"
                    @dblclick="startInlineEdit(r - 1, c - 1)"
                    @dragover.prevent
                    @drop="onDropField($event, r - 1, c - 1)"
                  >
                    <input
                      v-if="editingKey === `${r - 1}:${c - 1}`"
                      v-model="editingValue"
                      class="cell-editor"
                      autofocus
                      @blur="commitInlineEdit"
                      @keyup.enter="commitInlineEdit"
                    />
                    <span v-else>{{ getCellDisplay(r - 1, c - 1) }}</span>
                  </td>
                </template>
              </tr>
            </tbody>
          </table>
        </div>

        <!-- 底部多 Sheet 标签栏 -->
        <div class="sheet-tabs">
          <el-tag
            v-for="(s, idx) in template.sheets"
            :key="s.id"
            :type="idx === activeSheetIdx ? 'primary' : 'info'"
            :effect="idx === activeSheetIdx ? 'dark' : 'plain'"
            class="sheet-tab"
            @click="activeSheetIdx = idx"
          >
            {{ s.name }}
          </el-tag>
          <el-button size="small" text icon="Plus" @click="addSheet">新增 Sheet</el-button>
          <el-divider direction="vertical" />
          <el-button size="small" text @click="activeSheet.rowCount += 20">+20 行</el-button>
          <el-button size="small" text @click="activeSheet.colCount += 8">+8 列</el-button>
          <span style="font-size: 11px; color: #94a3b8; margin-left: auto">当前画布: {{ activeSheet.rowCount }} 行 × {{ activeSheet.colCount }} 列（滚动自动无限扩展）</span>
        </div>
      </div>

      <!-- 右侧属性配置面板 -->
      <div class="right-panel">
        <div class="panel-title">单元格属性 ({{ cellCoordLabel }})</div>
        <el-form label-width="76px" size="small" v-if="selected">
          <el-form-item label="扩展方向">
            <el-select v-model="bindingExpand" @change="updateBindingField('expandDirection', $event)">
              <el-option label="不扩展" value="NONE" />
              <el-option label="纵向明细" value="VERTICAL" />
              <el-option label="横向交叉" value="HORIZONTAL" />
            </el-select>
          </el-form-item>
          <el-form-item label="聚合方式">
            <el-select v-model="bindingAgg" @change="updateBindingField('aggregate', $event)">
              <el-option label="无" value="NONE" />
              <el-option label="求和 (SUM)" value="SUM" />
              <el-option label="均值 (AVG)" value="AVG" />
              <el-option label="计数 (COUNT)" value="COUNT" />
            </el-select>
          </el-form-item>
          <el-form-item label="分组字段">
            <el-switch v-model="bindingGroupBy" @change="updateBindingField('groupBy', $event)" />
          </el-form-item>
          <el-form-item label="主子关联列">
            <el-input v-model="bindingParentCell" placeholder="主表关联字段名" @change="updateBindingField('parentCell', $event)" />
          </el-form-item>
          <el-form-item label="条码/二维码">
            <el-select v-model="barcodeType" clearable placeholder="无" @change="setBarcode">
              <el-option label="二维码 (QRCode)" value="QRCODE" />
              <el-option label="条形码 (Code128)" value="CODE128" />
            </el-select>
          </el-form-item>
          <el-form-item label="在线填报">
            <el-switch v-model="fillEditable" @change="setFillEditable" />
          </el-form-item>
          <template v-if="fillEditable">
            <el-form-item label="控件类型">
              <el-select v-model="fillControlType" @change="setFillProp('controlType', $event)">
                <el-option label="文本输入" value="INPUT" />
                <el-option label="数字输入" value="NUMBER" />
                <el-option label="日期选择" value="DATE" />
              </el-select>
            </el-form-item>
            <el-form-item label="回写列名">
              <el-input v-model="fillTargetCol" placeholder="数据库列名" @change="setFillProp('targetColumn', $event)" />
            </el-form-item>
          </template>
          <el-form-item label="数字格式">
            <el-select v-model="cellFormatModel" clearable placeholder="默认" @change="setCellFormat">
              <el-option label="千分位 (#,##0.00)" value="#,##0.00" />
              <el-option label="整数 (#,##0)" value="#,##0" />
              <el-option label="百分比 (0.00%)" value="0.00%" />
            </el-select>
          </el-form-item>
          <el-divider>数据钻取</el-divider>
          <el-form-item label="目标报表">
            <el-input v-model="drillTargetId" placeholder="子报表或大屏 ID" @change="setDrillDown" />
          </el-form-item>
          <el-divider>条件预警</el-divider>
          <div style="display: flex; gap: 4px; margin-bottom: 6px">
            <el-select v-model="alertOp" style="width: 75px">
              <el-option label="<" value="LT" />
              <el-option label=">" value="GT" />
              <el-option label="=" value="EQ" />
              <el-option label=">=" value="GTE" />
              <el-option label="<=" value="LTE" />
            </el-select>
            <el-input v-model="alertThreshold" placeholder="阈值" />
          </div>
          <el-button size="small" style="width: 100%" @click="addCustomAlert">添加预警标红</el-button>
        </el-form>
      </div>
    </div>

    <!-- 右键菜单 -->
    <div v-if="ctxMenu.show" class="ctx-menu" :style="{ left: `${ctxMenu.x}px`, top: `${ctxMenu.y}px` }" @click.stop>
      <div class="ctx-item" @click="copyCell">复制单元格</div>
      <div class="ctx-item" @click="pasteCell">粘贴单元格</div>
      <div class="ctx-item" @click="insertRow(0)">向上插入行</div>
      <div class="ctx-item" @click="insertRow(1)">向下插入行</div>
      <div class="ctx-item" @click="deleteRow">删除当前行</div>
      <div class="ctx-item" @click="insertCol(0)">向左插入列</div>
      <div class="ctx-item" @click="insertCol(1)">向右插入列</div>
      <div class="ctx-item" @click="deleteCol">删除当前列</div>
      <div class="ctx-item" @click="clearCell">清空内容</div>
    </div>

    <!-- 条件查询参数配置 -->
    <el-dialog v-model="showQueryDialog" title="条件查询参数配置" width="600px">
      <el-button size="small" type="primary" style="margin-bottom: 10px" @click="addQueryParam">新增查询条件</el-button>
      <el-table :data="template.queryParams" border size="small">
        <el-table-column label="参数名 (SQL 中 ${name})">
          <template #default="{ row }"><el-input v-model="row.name" size="small" placeholder="region" /></template>
        </el-table-column>
        <el-table-column label="显示标签">
          <template #default="{ row }"><el-input v-model="row.label" size="small" placeholder="大区" /></template>
        </el-table-column>
        <el-table-column label="控件类型" width="120">
          <template #default="{ row }">
            <el-select v-model="row.type" size="small">
              <el-option label="文本" value="INPUT" />
              <el-option label="数字" value="NUMBER" />
              <el-option label="日期" value="DATE" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="70">
          <template #default="{ $index }">
            <el-button size="small" type="danger" link @click="template.queryParams?.splice($index, 1)">删</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <!-- 在线填报回写配置 -->
    <el-dialog v-model="showFillDialog" title="在线填报回写数据库配置" width="480px">
      <el-form label-width="100px" size="small">
        <el-form-item label="开启填报">
          <el-switch v-model="fillConfigModel.enabled" />
        </el-form-item>
        <el-form-item label="目标数据源">
          <el-select v-model="fillConfigModel.datasourceId" style="width: 100%">
            <el-option v-for="ds in datasources" :key="ds.id" :label="ds.name" :value="ds.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标表名">
          <el-input v-model="fillConfigModel.tableName" placeholder="例如 sales_order" />
        </el-form-item>
        <el-form-item label="主键列名">
          <el-input v-model="fillConfigModel.primaryKey" placeholder="默认 id" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button type="primary" @click="saveFillConfig">确定</el-button>
      </template>
    </el-dialog>

    <!-- 套打背景图与毫米级偏移配置 -->
    <el-dialog v-model="showPrintDialog" title="套打与精准打印设置" width="480px">
      <el-form label-width="120px" size="small">
        <el-form-item label="套打底图 URL">
          <el-input v-model="activeSheet.backgroundImage" placeholder="输入发票/证照扫描底图 URL" />
        </el-form-item>
        <el-form-item label="打印时隐藏底图">
          <el-switch v-model="printConfigModel.hideBackgroundOnPrint" />
        </el-form-item>
        <el-form-item label="纸张规格">
          <el-select v-model="printConfigModel.paperSize">
            <el-option label="A4" value="A4" />
            <el-option label="A3" value="A3" />
          </el-select>
        </el-form-item>
        <el-form-item label="水平偏移 (mm)">
          <el-input-number v-model="printConfigModel.offsetX" :step="0.5" :precision="1" />
        </el-form-item>
        <el-form-item label="垂直偏移 (mm)">
          <el-input-number v-model="printConfigModel.offsetY" :step="0.5" :precision="1" />
        </el-form-item>
        <el-form-item label="水印文字">
          <el-input v-model="activeSheet.watermark" placeholder="例如：内部机密" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button type="primary" @click="savePrintConfig">确定</el-button>
      </template>
    </el-dialog>

    <!-- 报表内嵌 ECharts 图表配置 -->
    <el-dialog v-model="showChartDialog" title="在当前单元格插入内嵌图表" width="460px">
      <el-form label-width="90px" size="small">
        <el-form-item label="图表类型">
          <el-select v-model="inlineChart.type">
            <el-option label="柱状图" value="bar" />
            <el-option label="折线图" value="line" />
            <el-option label="饼图" value="pie" />
            <el-option label="雷达图" value="radar" />
          </el-select>
        </el-form-item>
        <el-form-item label="数据集">
          <el-select v-model="inlineChart.datasetId">
            <el-option v-for="ds in datasets" :key="ds.id" :label="ds.name" :value="ds.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="标题">
          <el-input v-model="inlineChart.title" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button type="primary" @click="insertInlineChart">插入到选中单元格</el-button>
      </template>
    </el-dialog>

    <!-- AI 对话修改抽屉 -->
    <el-drawer v-model="showAiDrawer" title="AI 对话式报表助手" size="380px">
      <div class="ai-box">
        <p class="ai-tip">用自然语言修改当前报表，例如：“把标题改为2026华东销售报表”、“开启首行冻结”、“添加红色预警”。</p>
        <el-input v-model="aiPrompt" type="textarea" :rows="4" placeholder="输入修改指令..." />
        <el-button type="primary" style="margin-top: 12px; width: 100%" :loading="aiLoading" @click="runAiModify">
          执行 AI 修改
        </el-button>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { reportApi, type CellConfig, type ReportTemplate } from '@/api/report'

const route = useRoute()
const router = useRouter()

const template = reactive<ReportTemplate>({
  name: '未命名报表',
  category: '自定义',
  queryParams: [],
  fillConfig: { enabled: false, datasourceId: 'LOCAL', tableName: '', primaryKey: 'id' },
  sheets: [{
    id: 'sheet-1',
    name: 'Sheet1',
    rowCount: 25,
    colCount: 14,
    freezeRow: 0,
    freezeCol: 0,
    colWidths: {},
    rowHeights: {},
    merges: [],
    cells: {}
  }]
})

const datasets = ref<any[]>([])
const datasources = ref<any[]>([])
const activeDatasets = ref<string[]>([])
const activeSheetIdx = ref(0)
const selected = ref<{ r: number; c: number; r2: number; c2: number } | null>({ r: 0, c: 0, r2: 0, c2: 0 })
const editingKey = ref('')
const editingValue = ref('')
const formulaInput = ref('')
const fontSizeModel = ref(12)
const alignModel = ref<'left' | 'center' | 'right'>('left')
const textColorModel = ref('#303133')
const bgColorModel = ref('#FFFFFF')
const bindingExpand = ref('VERTICAL')
const bindingAgg = ref('NONE')
const bindingGroupBy = ref(false)
const bindingParentCell = ref('')
const barcodeType = ref('')
const fillEditable = ref(false)
const fillControlType = ref('INPUT')
const fillTargetCol = ref('')
const cellFormatModel = ref('')
const drillTargetId = ref('')
const alertOp = ref('LT')
const alertThreshold = ref('0')
const showPrintDialog = ref(false)
const showChartDialog = ref(false)
const showQueryDialog = ref(false)
const showFillDialog = ref(false)
const showAiDrawer = ref(false)
const aiPrompt = ref('')
const aiLoading = ref(false)

const history = ref<string[]>([])
const historyIdx = ref(-1)
const clipboardCell = ref<CellConfig | null>(null)
const ctxMenu = reactive({ show: false, x: 0, y: 0 })
const sheetContainerRef = ref<HTMLElement | null>(null)
const fillConfigModel = reactive({ enabled: false, datasourceId: 'LOCAL', tableName: '', primaryKey: 'id' })
const printConfigModel = reactive({ paperSize: 'A4', orientation: 'PORTRAIT', hideBackgroundOnPrint: true, offsetX: 0, offsetY: 0 })
const inlineChart = reactive({ type: 'bar', datasetId: '', title: '内嵌统计图' })

const activeSheet = computed(() => template.sheets[activeSheetIdx.value])
const currentCell = computed<CellConfig | undefined>(() => {
  if (!selected.value) return undefined
  return activeSheet.value.cells[`${selected.value.r}:${selected.value.c}`]
})

const cellCoordLabel = computed(() => {
  if (!selected.value) return 'A1'
  return `${colLabel(selected.value.c)}${selected.value.r + 1}`
})

function colLabel(idx: number) {
  let s = ''
  let c = idx + 1
  while (c > 0) {
    const rem = (c - 1) % 26
    s = String.fromCharCode(65 + rem) + s
    c = Math.floor((c - 1) / 26)
  }
  return s
}

function ensureCell(r: number, c: number): CellConfig {
  const key = `${r}:${c}`
  if (!activeSheet.value.cells[key]) {
    activeSheet.value.cells[key] = { row: r, col: c, value: '', style: { fontSize: 12, align: 'left' } }
  }
  return activeSheet.value.cells[key]
}

function selectCell(r: number, c: number, e: MouseEvent) {
  if (e.shiftKey && selected.value) {
    selected.value = { r: selected.value.r, c: selected.value.c, r2: r, c2: c }
  } else {
    selected.value = { r, c, r2: r, c2: c }
  }
  const cell = activeSheet.value.cells[`${r}:${c}`]
  formulaInput.value = cell?.expression || (cell?.value ?? '')
  fontSizeModel.value = cell?.style?.fontSize || 12
  alignModel.value = cell?.style?.align || 'left'
  textColorModel.value = cell?.style?.color || '#303133'
  bgColorModel.value = cell?.style?.backgroundColor || '#FFFFFF'
  bindingExpand.value = cell?.datasetBinding?.expandDirection || 'VERTICAL'
  bindingAgg.value = cell?.datasetBinding?.aggregate || 'NONE'
  bindingGroupBy.value = !!cell?.datasetBinding?.groupBy
  bindingParentCell.value = (cell?.datasetBinding as any)?.parentCell || ''
  barcodeType.value = cell?.barcode?.type || ''
  fillEditable.value = !!cell?.fillField?.editable
  fillControlType.value = cell?.fillField?.controlType || 'INPUT'
  fillTargetCol.value = cell?.fillField?.targetColumn || ''
  cellFormatModel.value = cell?.format || ''
  drillTargetId.value = (cell as any)?.drillDown?.targetId || ''
  ctxMenu.show = false
}

function isSelected(r: number, c: number) {
  if (!selected.value) return false
  const r1 = Math.min(selected.value.r, selected.value.r2)
  const r2 = Math.max(selected.value.r, selected.value.r2)
  const c1 = Math.min(selected.value.c, selected.value.c2)
  const c2 = Math.max(selected.value.c, selected.value.c2)
  return r >= r1 && r <= r2 && c >= c1 && c <= c2
}

function startInlineEdit(r: number, c: number) {
  editingKey.value = `${r}:${c}`
  const cell = activeSheet.value.cells[editingKey.value]
  editingValue.value = cell?.expression || (cell?.value ?? '')
}

function commitInlineEdit() {
  if (!editingKey.value) return
  const [r, c] = editingKey.value.split(':').map(Number)
  const cell = ensureCell(r, c)
  cell.value = editingValue.value
  formulaInput.value = editingValue.value
  editingKey.value = ''
}

function applyFormulaInput() {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  cell.value = formulaInput.value
}

function getCellDisplay(r: number, c: number) {
  const cell = activeSheet.value.cells[`${r}:${c}`]
  return cell?.value ?? ''
}

function cellInlineStyle(r: number, c: number) {
  const s = activeSheet.value.cells[`${r}:${c}`]?.style
  if (!s) return {}
  return {
    fontWeight: s.bold ? 'bold' : 'normal',
    fontStyle: s.italic ? 'italic' : 'normal',
    textDecoration: s.underline ? 'underline' : 'none',
    textAlign: s.align || 'left',
    color: s.color || '#303133',
    backgroundColor: s.backgroundColor || undefined,
    fontSize: `${s.fontSize || 12}px`
  }
}

function toggleStyle(prop: 'bold' | 'italic' | 'underline') {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  if (!cell.style) cell.style = {}
  cell.style[prop] = !cell.style[prop]
}

function setAlign(val: 'left' | 'center' | 'right') {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  if (!cell.style) cell.style = {}
  cell.style.align = val
}

function setBgColor(val: string | null) {
  if (!selected.value || !val) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  if (!cell.style) cell.style = {}
  cell.style.backgroundColor = val
}

function mergeSelected() {
  if (!selected.value) return
  const startRow = Math.min(selected.value.r, selected.value.r2)
  const endRow = Math.max(selected.value.r, selected.value.r2)
  const startCol = Math.min(selected.value.c, selected.value.c2)
  const endCol = Math.max(selected.value.c, selected.value.c2)
  if (startRow === endRow && startCol === endCol) return
  activeSheet.value.merges.push({ startRow, startCol, endRow, endCol })
}

function unmergeSelected() {
  if (!selected.value) return
  const { r, c } = selected.value
  activeSheet.value.merges = activeSheet.value.merges.filter(
    m => !(r >= m.startRow && r <= m.endRow && c >= m.startCol && c <= m.endCol)
  )
}

function isMergedHidden(r: number, c: number) {
  return activeSheet.value.merges.some(
    m => r >= m.startRow && r <= m.endRow && c >= m.startCol && c <= m.endCol && !(r === m.startRow && c === m.startCol)
  )
}

function getMergeSpan(r: number, c: number) {
  const m = activeSheet.value.merges.find(m => m.startRow === r && m.startCol === c)
  if (!m) return { rowspan: 1, colspan: 1 }
  return { rowspan: m.endRow - m.startRow + 1, colspan: m.endCol - m.startCol + 1 }
}

function freezeHere() {
  if (!selected.value) return
  activeSheet.value.freezeRow = selected.value.r
  activeSheet.value.freezeCol = selected.value.c
  ElMessage.success(`已冻结前 ${selected.value.r} 行`)
}

function onDragField(e: DragEvent, datasetId: string, fieldName: string) {
  e.dataTransfer?.setData('text/plain', JSON.stringify({ datasetId, fieldName }))
}

function onDropField(e: DragEvent, r: number, c: number) {
  const raw = e.dataTransfer?.getData('text/plain')
  if (!raw) return
  const { datasetId, fieldName } = JSON.parse(raw)
  selectCell(r, c, e)
  bindFieldToSelected(datasetId, fieldName)
}

function bindFieldToSelected(datasetId: string, fieldName: string) {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  cell.value = `#{${datasetId}.${fieldName}}`
  cell.datasetBinding = { datasetId, fieldName, expandDirection: 'VERTICAL', aggregate: 'NONE', groupBy: false }
  formulaInput.value = cell.value
}

function updateBindingField(key: string, val: any) {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  if (!cell.datasetBinding) cell.datasetBinding = { datasetId: '', fieldName: '' }
  ;(cell.datasetBinding as any)[key] = val
}

function setBarcode(val: string) {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  cell.barcode = val ? { type: val as any, width: 100, height: 100 } : undefined
}

function setFillEditable(val: boolean) {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  cell.fillField = val ? { editable: true, controlType: 'INPUT' } : undefined
}

function addSampleAlert() {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  if (!cell.alertRules) cell.alertRules = []
  cell.alertRules.push({ operator: 'LT', threshold: '0', color: '#F56C6C', backgroundColor: '#FEF0F0' })
  ElMessage.success('已添加条件预警规则')
}

function addSheet() {
  const idx = template.sheets.length + 1
  template.sheets.push({
    id: `sheet-${idx}`,
    name: `Sheet${idx}`,
    rowCount: 25,
    colCount: 14,
    freezeRow: 0,
    freezeCol: 0,
    colWidths: {},
    rowHeights: {},
    merges: [],
    cells: {}
  })
  activeSheetIdx.value = template.sheets.length - 1
}

async function saveTemplate() {
  const saved = await reportApi.saveTemplate(template)
  Object.assign(template, saved)
  ElMessage.success('报表模板已保存')
}

async function previewInline() {
  const saved = await reportApi.saveTemplate(template)
  router.push(`/preview/${saved.id}`)
}

async function runAiModify() {
  if (!aiPrompt.value.trim()) return
  aiLoading.value = true
  try {
    const updated = await reportApi.aiModifyReport(aiPrompt.value, template)
    Object.assign(template, updated)
    ElMessage.success('AI 修改已应用到画布')
    showAiDrawer.value = false
  } finally {
    aiLoading.value = false
  }
}

function pushHistory() {
  const snap = JSON.stringify(activeSheet.value.cells)
  history.value = history.value.slice(0, historyIdx.value + 1)
  history.value.push(snap)
  historyIdx.value = history.value.length - 1
}

function undo() {
  if (historyIdx.value <= 0) return
  historyIdx.value--
  activeSheet.value.cells = JSON.parse(history.value[historyIdx.value])
}

function redo() {
  if (historyIdx.value >= history.value.length - 1) return
  historyIdx.value++
  activeSheet.value.cells = JSON.parse(history.value[historyIdx.value])
}

function openContextMenu(r: number, c: number, e: MouseEvent) {
  selectCell(r, c, e)
  ctxMenu.x = e.clientX
  ctxMenu.y = e.clientY
  ctxMenu.show = true
}

function copyCell() {
  if (!selected.value) return
  const cell = activeSheet.value.cells[`${selected.value.r}:${selected.value.c}`]
  clipboardCell.value = cell ? JSON.parse(JSON.stringify(cell)) : null
  ctxMenu.show = false
}

function pasteCell() {
  if (!selected.value || !clipboardCell.value) return
  pushHistory()
  const copy = JSON.parse(JSON.stringify(clipboardCell.value))
  copy.row = selected.value.r
  copy.col = selected.value.c
  activeSheet.value.cells[`${selected.value.r}:${selected.value.c}`] = copy
  ctxMenu.show = false
}

function insertRow(offset: number) {
  if (!selected.value) return
  pushHistory()
  const targetRow = selected.value.r + offset
  const newCells: Record<string, CellConfig> = {}
  for (const cell of Object.values(activeSheet.value.cells)) {
    const r = cell.row >= targetRow ? cell.row + 1 : cell.row
    newCells[`${r}:${cell.col}`] = { ...cell, row: r }
  }
  activeSheet.value.cells = newCells
  activeSheet.value.rowCount += 1
  ctxMenu.show = false
}

function deleteRow() {
  if (!selected.value) return
  pushHistory()
  const targetRow = selected.value.r
  const newCells: Record<string, CellConfig> = {}
  for (const cell of Object.values(activeSheet.value.cells)) {
    if (cell.row === targetRow) continue
    const r = cell.row > targetRow ? cell.row - 1 : cell.row
    newCells[`${r}:${cell.col}`] = { ...cell, row: r }
  }
  activeSheet.value.cells = newCells
  ctxMenu.show = false
}

function insertCol(offset: number) {
  if (!selected.value) return
  pushHistory()
  const targetCol = selected.value.c + offset
  const newCells: Record<string, CellConfig> = {}
  for (const cell of Object.values(activeSheet.value.cells)) {
    const c = cell.col >= targetCol ? cell.col + 1 : cell.col
    newCells[`${cell.row}:${c}`] = { ...cell, col: c }
  }
  activeSheet.value.cells = newCells
  activeSheet.value.colCount += 1
  ctxMenu.show = false
}

function deleteCol() {
  if (!selected.value) return
  pushHistory()
  const targetCol = selected.value.c
  const newCells: Record<string, CellConfig> = {}
  for (const cell of Object.values(activeSheet.value.cells)) {
    if (cell.col === targetCol) continue
    const c = cell.col > targetCol ? cell.col - 1 : cell.col
    newCells[`${cell.row}:${c}`] = { ...cell, col: c }
  }
  activeSheet.value.cells = newCells
  ctxMenu.show = false
}

function onSheetScroll() {
  const el = sheetContainerRef.value
  if (!el) return
  if (el.scrollTop + el.clientHeight >= el.scrollHeight - 40) {
    activeSheet.value.rowCount += 15
  }
  if (el.scrollLeft + el.clientWidth >= el.scrollWidth - 60) {
    activeSheet.value.colCount += 5
  }
}

function clearCell() {
  if (!selected.value) return
  pushHistory()
  delete activeSheet.value.cells[`${selected.value.r}:${selected.value.c}`]
  ctxMenu.show = false
}

function setFontSize(val: number) {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  if (!cell.style) cell.style = {}
  cell.style.fontSize = val
}

function setTextColor(val: string | null) {
  if (!selected.value || !val) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  if (!cell.style) cell.style = {}
  cell.style.color = val
}

function setCellFormat(val: string) {
  if (!selected.value) return
  ensureCell(selected.value.r, selected.value.c).format = val
}

function setFillProp(key: 'controlType' | 'targetColumn', val: string) {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  if (!cell.fillField) cell.fillField = { editable: true, controlType: 'INPUT' }
  ;(cell.fillField as any)[key] = val
}

function setDrillDown() {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c) as any
  cell.drillDown = drillTargetId.value ? { targetType: 'REPORT', targetId: drillTargetId.value, paramMappings: {} } : undefined
}

function addCustomAlert() {
  if (!selected.value) return
  const cell = ensureCell(selected.value.r, selected.value.c)
  if (!cell.alertRules) cell.alertRules = []
  cell.alertRules.push({ operator: alertOp.value, threshold: alertThreshold.value, color: '#F56C6C', backgroundColor: '#FEF0F0' })
  ElMessage.success('已添加条件预警规则')
}

function addQueryParam() {
  if (!template.queryParams) template.queryParams = []
  template.queryParams.push({ name: '', label: '', type: 'INPUT', defaultValue: '' })
}

function saveFillConfig() {
  template.fillConfig = { ...fillConfigModel }
  showFillDialog.value = false
  ElMessage.success('填报配置已更新')
}

function savePrintConfig() {
  template.printConfig = { ...printConfigModel }
  showPrintDialog.value = false
  ElMessage.success('套打设置已更新')
}

function insertInlineChart() {
  if (!selected.value) return
  pushHistory()
  const cell = ensureCell(selected.value.r, selected.value.c)
  cell.value = `CHART:${JSON.stringify(inlineChart)}`
  showChartDialog.value = false
  ElMessage.success('已插入内嵌图表')
}

function startColResize(colIdx: number, e: MouseEvent) {
  const startX = e.clientX
  const origW = activeSheet.value.colWidths[colIdx] || 110
  const onMove = (me: MouseEvent) => {
    activeSheet.value.colWidths[colIdx] = Math.max(50, origW + me.clientX - startX)
  }
  const onUp = () => {
    window.removeEventListener('mousemove', onMove)
    window.removeEventListener('mouseup', onUp)
  }
  window.addEventListener('mousemove', onMove)
  window.addEventListener('mouseup', onUp)
}

function startRowResize(rowIdx: number, e: MouseEvent) {
  const startY = e.clientY
  const origH = activeSheet.value.rowHeights[rowIdx] || 28
  const onMove = (me: MouseEvent) => {
    activeSheet.value.rowHeights[rowIdx] = Math.max(20, origH + me.clientY - startY)
  }
  const onUp = () => {
    window.removeEventListener('mousemove', onMove)
    window.removeEventListener('mouseup', onUp)
  }
  window.addEventListener('mousemove', onMove)
  window.addEventListener('mouseup', onUp)
}

onMounted(async () => {
  window.addEventListener('click', () => { ctxMenu.show = false })
  datasources.value = await reportApi.listDataSources()
  datasets.value = await reportApi.listDatasets()
  for (const ds of datasets.value) {
    if (!ds.fields || ds.fields.length === 0) {
      try {
        const rows = await reportApi.previewDataset(ds.id, {})
        if (rows && rows.length > 0) {
          ds.fields = Object.keys(rows[0]).map(k => ({
            name: k,
            label: k,
            dataType: typeof rows[0][k] === 'number' ? 'NUMBER' : 'STRING'
          }))
        }
      } catch {
      }
    }
  }
  activeDatasets.value = datasets.value.map((d: any) => d.id)
  const id = route.params.id as string | undefined
  if (id) {
    const loaded = await reportApi.getTemplate(id)
    if (loaded) {
      Object.assign(template, loaded)
      if (loaded.fillConfig) Object.assign(fillConfigModel, loaded.fillConfig)
    }
  }
  pushHistory()
})
</script>

<style scoped>
.designer-root { display: flex; flex-direction: column; height: 100vh; background: #fff; }
.toolbar { display: flex; justify-content: space-between; align-items: center; padding: 10px 16px; border-bottom: 1px solid #e2e8f0; background: #ffffff; gap: 8px; box-shadow: 0 1px 4px rgba(15, 23, 42, 0.04); z-index: 5; }
.tb-left { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.formula-bar { display: flex; align-items: center; gap: 10px; padding: 8px 16px; border-bottom: 1px solid #e2e8f0; background: #f8fafc; }
.coord-tag { min-width: 52px; text-align: center; font-weight: 700; font-family: monospace; }
.fx-label { font-style: italic; font-weight: 700; color: #2563eb; }
.workspace { flex: 1; display: flex; overflow: hidden; }
.left-panel { width: 240px; border-right: 1px solid #e2e8f0; overflow-y: auto; padding: 12px; background: #f8fafc; }
.right-panel { width: 260px; border-left: 1px solid #e2e8f0; overflow-y: auto; padding: 14px; background: #ffffff; }
.panel-title { font-size: 13px; font-weight: 700; color: #0f172a; margin-bottom: 12px; padding-bottom: 8px; border-bottom: 1px solid #e2e8f0; }
.field-chip { display: flex; align-items: center; justify-content: space-between; gap: 6px; padding: 7px 10px; margin-bottom: 6px; background: #fff; border: 1px solid #e2e8f0; border-radius: 8px; cursor: grab; font-size: 12px; transition: all 0.15s ease; }
.field-chip:hover { border-color: #2563eb; color: #1d4ed8; box-shadow: 0 2px 6px rgba(37, 99, 235, 0.12); transform: translateX(2px); }
.canvas-panel { flex: 1; display: flex; flex-direction: column; overflow: hidden; }
.sheet-container { flex: 1; overflow: auto; position: relative; }
.excel-table { border-collapse: collapse; table-layout: fixed; }
.corner-th, .col-th, .row-th { background: #f1f5f9; border: 1px solid #cbd5e1; font-size: 11px; color: #64748b; text-align: center; user-select: none; position: relative; }
.col-resizer { position: absolute; right: 0; top: 0; width: 5px; height: 100%; cursor: col-resize; }
.row-resizer { position: absolute; left: 0; bottom: 0; width: 100%; height: 4px; cursor: row-resize; }
.corner-th, .row-th { width: 42px; height: 28px; }
.col-th { width: 110px; height: 26px; }
.excel-cell { width: 110px; height: 28px; border: 1px solid #e2e8f0; padding: 0 6px; font-size: 12px; position: relative; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; cursor: cell; }
.excel-cell.is-selected { outline: 2px solid #2563eb; outline-offset: -2px; background-color: rgba(37, 99, 235, 0.05); }
.excel-cell.is-frozen-row { position: sticky; top: 0; z-index: 2; }
.cell-editor { width: 100%; height: 100%; border: none; outline: none; font-size: 12px; background: #fff; }
.sheet-tabs { display: flex; align-items: center; gap: 6px; padding: 6px 12px; border-top: 1px solid #e2e8f0; background: #f8fafc; }
.sheet-tab { cursor: pointer; }
.ai-tip { font-size: 13px; color: #64748b; line-height: 1.6; }
.ctx-menu { position: fixed; z-index: 9999; background: #fff; border: 1px solid #cbd5e1; border-radius: 6px; box-shadow: 0 4px 12px rgba(0, 0, 0, 0.12); padding: 4px 0; min-width: 140px; }
.ctx-item { padding: 7px 14px; font-size: 12px; color: #334155; cursor: pointer; }
.ctx-item:hover { background: #eff6ff; color: #1d4ed8; }
</style>
