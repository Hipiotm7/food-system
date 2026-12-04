/**
 * 一条命令干净启动演示环境：在 food-system/web 下执行 `npm run demo`
 *
 * 设计取舍（改动最小 / 最易回退）：
 * - 不修改 serve.js、demoApi.js 或任何既有业务代码，只在进程内设置环境变量后动态加载入口；
 * - 强制 GS_MODE=demo 走内置 Node 镜像，无需 Java / MySQL / 外部后端，也不依赖公网；
 * - 每次启动把状态文件指向系统临时目录里的全新文件，保证「干净基线」：
 *   3 仓 / 4050 吨 / 1 条库存预警 / 2 条温湿度告警 / 0 备份；
 * - 原有 `npm start` / `npm run dev` / 反代真实 Spring Boot 的路径完全保留。
 */
import os from 'node:os'
import path from 'node:path'

const port = process.env.PORT || '4173'
const state = path.join(os.tmpdir(), 'grain_shield_demo_' + Date.now() + '.json')

process.env.GS_MODE = 'demo'
process.env.PORT = port
process.env.GS_STATE = state

console.log('[demo] 干净演示环境启动中…')
console.log('[demo] 状态文件（全新，不读写任何旧状态）: ' + state)
console.log('[demo] 访问地址: http://localhost:' + port)
console.log('[demo] 演示账号: admin / 123456（管理员）、keeper / 123456（仓管员）')

await import('./serve.js')
