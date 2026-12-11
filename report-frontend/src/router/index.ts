import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/reports' },
    { path: '/reports', name: 'Reports', component: () => import('@/views/ReportListView.vue') },
    { path: '/designer/:id?', name: 'Designer', component: () => import('@/views/ExcelDesignerView.vue') },
    { path: '/preview/:id', name: 'Preview', component: () => import('@/views/ReportPreviewView.vue') },
    { path: '/dashboards', name: 'Dashboards', component: () => import('@/views/DashboardStudioView.vue') },
    { path: '/datasources', name: 'Datasources', component: () => import('@/views/DatasourceView.vue') },
    { path: '/ai', name: 'AiStudio', component: () => import('@/views/AiChatBiView.vue') }
  ]
})

export default router
