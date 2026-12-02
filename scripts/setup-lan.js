// 自动探测本机局域网 IPv4，并写入 miniprogram/config/env.js 的 LAN_IP。
// 用法（项目根目录执行）：node scripts/setup-lan.js
// 目的：真机预览时小程序能访问电脑上的 Docker 后端，且不硬编码任何 IP。
const os = require('os');
const fs = require('fs');
const path = require('path');

const envPath = path.resolve(__dirname, '..', 'miniprogram', 'config', 'env.js');
const interfaces = os.networkInterfaces();
const candidates = [];

Object.keys(interfaces).forEach((name) => {
  (interfaces[name] || []).forEach((addr) => {
    const family = addr.family === 'IPv4' || addr.family === 4;
    if (family && !addr.internal) candidates.push({ name, address: addr.address });
  });
});

// 优先常见的家用/校园局域网网段，避免选到虚拟网卡（Docker / WSL / VPN）
function score(ip) {
  if (ip.startsWith('192.168.')) return 0;
  if (ip.startsWith('10.')) return 1;
  if (/^172\.(1[6-9]|2\d|3[01])\./.test(ip)) return 2;
  return 3;
}
candidates.sort((a, b) => score(a.address) - score(b.address));

if (candidates.length === 0) {
  console.error('未找到局域网 IPv4 地址，请确认电脑已连接 WiFi 或网线。');
  process.exit(1);
}

const ip = candidates[0].address;
let source = fs.readFileSync(envPath, 'utf8');
const pattern = /(LAN_IP:\s*)'[^']*'/;
if (!pattern.test(source)) {
  console.error('env.js 中未找到 LAN_IP 字段，未做任何修改。');
  process.exit(1);
}
source = source.replace(pattern, `$1'${ip}'`);
fs.writeFileSync(envPath, source, 'utf8');

console.log('已写入局域网地址: ' + ip + ' (网卡 ' + candidates[0].name + ')');
console.log('真机预览将访问: http://' + ip + ':8080');
console.log('请确保手机与电脑在同一 WiFi，且电脑防火墙放行 8080 端口。');
if (candidates.length > 1) {
  console.log('其他候选地址: ' + candidates.slice(1).map((c) => c.address).join(', '));
  console.log('若上面的地址不可用，请把 env.js 的 LAN_IP 改为正确的那个，再重新编译。');
}
