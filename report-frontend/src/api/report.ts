import axios from 'axios'

const http = axios.create({
  baseURL: '/api/report',
  timeout: 30000
})

export interface CellStyleConfig {
  fontFamily?: string
  fontSize?: number
  bold?: boolean
  italic?: boolean
  underline?: boolean
  color?: string
  backgroundColor?: string
  align?: 'left' | 'center' | 'right'
  verticalAlign?: string
  wrapText?: boolean
}

export interface DatasetBinding {
  datasetId: string
  fieldName: string
  expandDirection?: 'NONE' | 'VERTICAL' | 'HORIZONTAL'
  aggregate?: 'NONE' | 'SUM' | 'AVG' | 'COUNT' | 'MAX' | 'MIN'
  groupBy?: boolean
}

export interface AlertRule {
  operator: string
  threshold: string
  color?: string
  backgroundColor?: string
}

export interface BarcodeConfig {
  type: 'QRCODE' | 'CODE128' | 'EAN13'
  width: number
  height: number
}

export interface FillFieldConfig {
  editable: boolean
  controlType: 'INPUT' | 'NUMBER' | 'SELECT' | 'DATE'
  required?: boolean
  targetColumn?: string
}

export interface CellConfig {
  row: number
  col: number
  value?: any
  expression?: string
  format?: string
  style?: CellStyleConfig
  datasetBinding?: DatasetBinding
  alertRules?: AlertRule[]
  barcode?: BarcodeConfig
  fillField?: FillFieldConfig
}

export interface MergeRange {
  startRow: number
  startCol: number
  endRow: number
  endCol: number
}

export interface SheetConfig {
  id: string
  name: string
  rowCount: number
  colCount: number
  freezeRow: number
  freezeCol: number
  colWidths: Record<number, number>
  rowHeights: Record<number, number>
  merges: MergeRange[]
  cells: Record<string, CellConfig>
  backgroundImage?: string
  watermark?: string
}

export interface ReportTemplate {
  id?: string
  code?: string
  name: string
  category?: string
  description?: string
  sheets: SheetConfig[]
  queryParams?: Array<{ name: string; label: string; type: string; defaultValue?: string }>
  fillConfig?: { enabled: boolean; datasourceId?: string; tableName?: string; primaryKey?: string }
  printConfig?: { paperSize: string; orientation: string; hideBackgroundOnPrint: boolean; offsetX: number; offsetY: number }
}

export interface DashboardComponent {
  id: string
  title: string
  type: string
  x: number
  y: number
  w: number
  h: number
  zIndex?: number
  gridX: number
  gridY: number
  gridW: number
  gridH: number
  datasetId?: string
  dimensionFields: string[]
  metricFields: string[]
  echartsOption?: Record<string, any>
}

export interface DashboardConfig {
  id?: string
  name: string
  layoutMode: 'CANVAS' | 'GRID'
  width: number
  height: number
  backgroundColor: string
  components: DashboardComponent[]
  linkages: Array<{ sourceId: string; targetId: string; sourceField: string; targetParam: string }>
}

export const reportApi = {
  listDialects: () => http.get('/dialects').then(r => r.data),
  listDataSources: () => http.get('/datasources').then(r => r.data),
  saveDataSource: (data: any) => http.post('/datasources', data).then(r => r.data),
  deleteDataSource: (id: string) => http.delete(`/datasources/${id}`),
  testDataSource: (data: any) => http.post('/datasources/test', data).then(r => r.data),
  listTables: (id: string) => http.get(`/datasources/${id}/tables`).then(r => r.data),

  listDatasets: () => http.get('/datasets').then(r => r.data),
  saveDataset: (data: any) => http.post('/datasets', data).then(r => r.data),
  deleteDataset: (id: string) => http.delete(`/datasets/${id}`),
  previewDataset: (id: string, params = {}) => http.post(`/datasets/${id}/preview`, params).then(r => r.data),

  listTemplates: () => http.get<ReportTemplate[]>('/templates').then(r => r.data),
  getTemplate: (id: string) => http.get<ReportTemplate>(`/templates/${id}`).then(r => r.data),
  saveTemplate: (tpl: ReportTemplate) => http.post<ReportTemplate>('/templates', tpl).then(r => r.data),
  deleteTemplate: (id: string) => http.delete(`/templates/${id}`),
  listTemplateVersions: (id: string) => http.get(`/templates/${id}/versions`).then(r => r.data),
  rollbackTemplateVersion: (id: string, versionId: string) => http.post<ReportTemplate>(`/templates/${id}/rollback/${versionId}`).then(r => r.data),
  renderTemplate: (id: string, params = {}) => http.post(`/templates/${id}/render`, params).then(r => r.data),
  renderInline: (template: ReportTemplate, params = {}) => http.post('/templates/render-inline', { template, params }).then(r => r.data),
  submitFill: (id: string, rows: any[]) => http.post(`/templates/${id}/fill`, rows).then(r => r.data),

  exportReport: async (format: 'excel' | 'pdf' | 'word' | 'png', rendered: any, filename: string) => {
    const resp = await http.post(`/export/${format}`, rendered, { responseType: 'blob' })
    const extMap: Record<string, string> = { excel: 'xlsx', pdf: 'pdf', word: 'docx', png: 'png' }
    const url = URL.createObjectURL(resp.data)
    const a = document.createElement('a')
    a.href = url
    a.download = `${filename}.${extMap[format] || format}`
    a.click()
    URL.revokeObjectURL(url)
  },

  listDashboards: () => http.get<DashboardConfig[]>('/dashboards').then(r => r.data),
  getDashboard: (id: string) => http.get<DashboardConfig>(`/dashboards/${id}`).then(r => r.data),
  saveDashboard: (dc: DashboardConfig) => http.post<DashboardConfig>('/dashboards', dc).then(r => r.data),
  deleteDashboard: (id: string) => http.delete(`/dashboards/${id}`),

  aiGenerateReport: (prompt: string, datasetId: string, fields: string[]) =>
    http.post<ReportTemplate>('/ai/generate-report', { prompt, datasetId, fields }).then(r => r.data),
  aiModifyReport: (prompt: string, template: ReportTemplate) =>
    http.post<ReportTemplate>('/ai/modify-report', { prompt, template }).then(r => r.data),
  aiGenerateDashboard: (prompt: string, datasetId: string, fields: string[]) =>
    http.post<DashboardConfig>('/ai/generate-dashboard', { prompt, datasetId, fields }).then(r => r.data),
  chatBi: (question: string, datasourceId = 'LOCAL') =>
    http.post('/ai/chatbi', { question, datasourceId }).then(r => r.data),
  getAiConfig: () => http.get('/ai/config').then(r => r.data),
  updateAiConfig: (cfg: any) => http.post('/ai/config', cfg).then(r => r.data),
  listAiSessions: () => http.get('/ai/sessions').then(r => r.data),
  saveAiSession: (session: any) => http.post('/ai/sessions', session).then(r => r.data),
  deleteAiSession: (id: string) => http.delete(`/ai/sessions/${id}`)
}
