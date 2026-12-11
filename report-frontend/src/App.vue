<template>
  <el-container class="app-shell">
    <el-aside v-if="!isEmbed" width="220px" class="app-aside no-print">
      <div class="brand">
        <div class="brand-logo">
          <el-icon :size="20" color="#ffffff"><DataAnalysis /></el-icon>
        </div>
        <div class="brand-text">
          <div class="brand-title">宝奇自研AI报表</div>
          <div class="brand-sub">BI &amp; Report Studio</div>
        </div>
      </div>
      <el-menu
        :default-active="activeMenu"
        router
        background-color="transparent"
        text-color="#94a3b8"
        active-text-color="#ffffff"
        class="aside-menu"
      >
        <el-menu-item index="/reports">
          <el-icon><Document /></el-icon>
          <span>报表中心</span>
        </el-menu-item>
        <el-menu-item index="/designer">
          <el-icon><Grid /></el-icon>
          <span>类 Excel 设计器</span>
        </el-menu-item>
        <el-menu-item index="/dashboards">
          <el-icon><Monitor /></el-icon>
          <span>可视化大屏 & 看板</span>
        </el-menu-item>
        <el-menu-item index="/datasources">
          <el-icon><Coin /></el-icon>
          <span>数据源 & 数据集</span>
        </el-menu-item>
        <el-menu-item index="/ai">
          <el-icon><MagicStick /></el-icon>
          <span>AI 建表 & ChatBI</span>
        </el-menu-item>
      </el-menu>
      <div class="aside-footer">
        <el-tag size="small" type="success" effect="dark">Spring Boot Starter</el-tag>
        <div class="sub">Vue 3 + Element Plus</div>
      </div>
    </el-aside>

    <el-main class="app-main">
      <router-view />
    </el-main>
  </el-container>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const isEmbed = computed(() => route.query.embed === '1')
const activeMenu = computed(() => {
  if (route.path.startsWith('/designer')) return '/designer'
  return route.path
})
</script>

<style scoped>
.app-shell {
  width: 100vw;
  height: 100vh;
  overflow: hidden;
}
.app-aside {
  background: linear-gradient(180deg, #0b1120 0%, #0f172a 60%, #111c33 100%);
  display: flex;
  flex-direction: column;
  border-right: 1px solid rgba(148, 163, 184, 0.12);
}
.brand {
  height: 68px;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 18px;
  border-bottom: 1px solid rgba(148, 163, 184, 0.1);
}
.brand-logo {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, #2563eb, #06b6d4);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4px 12px rgba(37, 99, 235, 0.4);
}
.brand-title {
  color: #f8fafc;
  font-weight: 700;
  font-size: 15px;
  letter-spacing: 0.3px;
}
.brand-sub {
  color: #64748b;
  font-size: 11px;
  margin-top: 2px;
}
.aside-menu {
  flex: 1;
  border-right: none;
  padding: 10px 8px;
}
.aside-menu :deep(.el-menu-item) {
  border-radius: 10px;
  margin-bottom: 4px;
  height: 44px;
  transition: all 0.2s ease;
}
.aside-menu :deep(.el-menu-item:hover) {
  background-color: rgba(255, 255, 255, 0.06) !important;
  color: #f8fafc !important;
}
.aside-menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(90deg, rgba(37, 99, 235, 0.9), rgba(14, 165, 233, 0.85)) !important;
  box-shadow: 0 4px 12px rgba(37, 99, 235, 0.35);
  font-weight: 600;
}
.aside-footer {
  margin: 12px;
  padding: 12px 14px;
  border-radius: 10px;
  background: rgba(30, 41, 59, 0.6);
  border: 1px solid rgba(148, 163, 184, 0.12);
  color: #94a3b8;
  font-size: 12px;
}
.aside-footer .sub {
  margin-top: 6px;
}
.app-main {
  padding: 0;
  height: 100vh;
  overflow: auto;
  background-color: var(--bq-bg);
}
</style>
