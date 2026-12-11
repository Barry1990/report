<template>
  <el-container class="app-shell">
    <el-aside v-if="!isEmbed" width="220px" class="app-aside no-print">
      <div class="brand">
        <el-icon :size="22" color="#60A5FA"><DataAnalysis /></el-icon>
        <span>宝奇自研AI报表</span>
      </div>
      <el-menu
        :default-active="activeMenu"
        router
        background-color="#0f172a"
        text-color="#cbd5e1"
        active-text-color="#38bdf8"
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
  background-color: #0f172a;
  display: flex;
  flex-direction: column;
  border-right: 1px solid #1e293b;
}
.brand {
  height: 56px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 18px;
  color: #f8fafc;
  font-weight: 700;
  font-size: 16px;
  border-bottom: 1px solid #1e293b;
}
.aside-menu {
  flex: 1;
  border-right: none;
}
.aside-footer {
  padding: 14px 18px;
  border-top: 1px solid #1e293b;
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
  background-color: #f5f7fa;
}
</style>
