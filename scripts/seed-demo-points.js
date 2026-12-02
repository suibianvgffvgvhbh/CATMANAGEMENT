// 演示数据生成 / 校准：把投喂点位对齐到校园中心（沈阳理工大学浑南校区）
//
// 用法（项目根目录）：
//   node scripts/seed-demo-points.js                          # 用 campus.js 的校园中心
//   node scripts/seed-demo-points.js --checkins false         # 只校准点位，不生成打卡动态
//   node scripts/seed-demo-points.js --lat 41.7 --lng 123.4  # 临时覆盖中心（换校区）
//
// 坐标唯一来源是 miniprogram/config/campus.js，由用户明确提供并确认，
// 取自 wx.getLocation({ type: 'gcj02' }) / 小程序地图选点，属于 GCJ-02。
// 不要用百度 BD-09 / GPS WGS-84 覆盖，否则会产生数百米偏移、打卡必然提示距离过远。
//
// 行为：同名点位已存在但坐标偏离时执行 PUT 校准（保留 id 与历史打卡引用），
// 不存在才新建；按名称 + 5m 偏差去重，可重复执行。
// 仅用于本地 / 局域网演示（依赖 dev 模式的 admin / user 测试账号）。

const http = require('http');
const { CAMPUS_CENTER, CAMPUS_NAME } = require('../miniprogram/config/campus.js');

function parseArgs(argv) {
  const out = { host: 'http://127.0.0.1:8080' };
  for (let i = 0; i < argv.length; i += 1) {
    const key = argv[i];
    if (!key.startsWith('--')) continue;
    const name = key.slice(2);
    const value = argv[i + 1] && !argv[i + 1].startsWith('--') ? argv[++i] : 'true';
    out[name] = value;
  }
  return out;
}

function call(base, method, path, body, token) {
  return new Promise((resolve, reject) => {
    const url = new URL(path, base);
    const data = body ? JSON.stringify(body) : null;
    const headers = { 'Content-Type': 'application/json' };
    if (token) headers.Authorization = `Bearer ${token}`;
    if (data) headers['Content-Length'] = Buffer.byteLength(data);
    const req = http.request(
      { hostname: url.hostname, port: url.port, path: url.pathname + url.search, method, headers },
      (res) => {
        let buf = '';
        res.on('data', (c) => { buf += c; });
        res.on('end', () => {
          try { resolve(JSON.parse(buf)); } catch (e) { reject(new Error(`响应不是 JSON: ${buf.slice(0, 160)}`)); }
        });
      },
    );
    req.on('error', reject);
    if (data) req.write(data);
    req.end();
  });
}

function distanceMeters(a, b) {
  const R = 6371000;
  const rad = (d) => (d * Math.PI) / 180;
  const dLat = rad(Number(b.lat) - Number(a.lat));
  const dLng = rad(Number(b.lng) - Number(a.lng));
  const s = Math.sin(dLat / 2) ** 2
    + Math.cos(rad(Number(a.lat))) * Math.cos(rad(Number(b.lat))) * Math.sin(dLng / 2) ** 2;
  return Math.round(2 * R * Math.asin(Math.sqrt(s)));
}

// 相对校园中心的偏移量（度）。1e-4 纬度约 11m，1e-4 经度在北纬 41° 约 8.3m。
// 三个点都在 40m 内，位于校园内部，远小于 150m 打卡阈值。
const DEMO = [
  { name: '图书馆东侧猫屋', description: '常备猫粮与清水，投喂后请清理残渣，雨天注意加盖', dLat: 0, dLng: 0 },
  { name: '宿舍区花坛投喂点', description: '晚间常有橘猫出没，猫粮放在花坛西侧石板下', dLat: 0.00030, dLng: 0.00020 },
  { name: '食堂后侧花园', description: '每日两次补粮，禁止投喂人类剩饭剩菜', dLat: -0.00025, dLng: 0.00030 },
];

const NOTES = [
  '已补猫粮和清水，猫屋干净，状态良好',
  '见到两只橘猫进食，已清理餐盒',
  '补粮完成，未发现异常',
];

(async () => {
  const args = parseArgs(process.argv.slice(2));
  const lat = args.lat !== undefined ? Number(args.lat) : CAMPUS_CENTER && CAMPUS_CENTER.lat;
  const lng = args.lng !== undefined ? Number(args.lng) : CAMPUS_CENTER && CAMPUS_CENTER.lng;
  if (!Number.isFinite(lat) || !Number.isFinite(lng)) {
    console.error('未取到校园中心坐标：请检查 miniprogram/config/campus.js，或传 --lat / --lng');
    process.exit(1);
  }
  const base = args.host;
  console.log(`校园中心（GCJ-02）: ${CAMPUS_NAME || '自定义'}  ${lat.toFixed(7)}, ${lng.toFixed(7)}`);

  const admin = await call(base, 'POST', '/api/v1/auth/login', { code: 'admin' });
  if (admin.code !== 0 || !admin.data || !admin.data.token) {
    throw new Error(`管理员登录失败: ${admin.code} ${admin.message}`);
  }
  const adminToken = admin.data.token;

  // 只查「在用」点位，天然避开 V2 下架的北京同名示例
  const existing = await call(base, 'GET', '/api/v1/points?size=100', null, adminToken);
  if (existing.code !== 0) throw new Error(`读取点位失败: ${existing.message}`);
  const byName = new Map((existing.data.list || []).map((p) => [p.name, p]));

  const created = [];
  let updated = 0;
  for (const d of DEMO) {
    const target = {
      name: d.name,
      description: d.description,
      lat: Number((lat + d.dLat).toFixed(7)),
      lng: Number((lng + d.dLng).toFixed(7)),
      coverImg: '',
    };
    const old = byName.get(d.name);
    if (old) {
      const drift = distanceMeters({ lat: old.lat, lng: old.lng }, target);
      if (drift <= 5) {
        console.log(`已对齐（跳过）: ${d.name} (${target.lat}, ${target.lng})`);
        continue;
      }
      const res = await call(base, 'PUT', `/api/v1/admin/points/${old.id}`, target, adminToken);
      if (res.code !== 0) throw new Error(`校准「${d.name}」失败: ${res.code} ${res.message}`);
      updated += 1;
      console.log(`已校准 ${old.id}: ${d.name} 偏移 ${drift}m -> (${target.lat}, ${target.lng})`);
    } else {
      const res = await call(base, 'POST', '/api/v1/admin/points', target, adminToken);
      if (res.code !== 0) throw new Error(`创建点位「${d.name}」失败: ${res.code} ${res.message}`);
      const id = res.data && (res.data.id || res.data);
      created.push({ id, ...target });
      console.log(`已新建点位 ${id}: ${d.name} (${target.lat}, ${target.lng})`);
    }
  }

  if (args.checkins === 'false' || created.length === 0) {
    console.log('\n未生成新的打卡动态（无新建点位，或已指定 --checkins false）。');
  } else {
    const user = await call(base, 'POST', '/api/v1/auth/login', { code: 'user', nickname: '演示用户' });
    if (user.code !== 0 || !user.data || !user.data.token) {
      throw new Error(`普通用户登录失败: ${user.code} ${user.message}`);
    }
    const userToken = user.data.token;
    for (let i = 0; i < created.length; i += 1) {
      const p = created[i];
      if (!p.id) continue;
      const res = await call(base, 'POST', '/api/v1/checkins', {
        pointId: p.id,
        images: [],
        note: NOTES[i % NOTES.length],
        lat,
        lng,
      }, userToken);
      const checkinId = res.data && (res.data.id || res.data);
      console.log(res.code === 0
        ? `已生成打卡动态: ${p.name} -> id ${checkinId}`
        : `打卡动态跳过（${p.name}）: ${res.code} ${res.message}`);
    }
  }

  const after = await call(base, 'GET', `/api/v1/points?size=100&lat=${lat}&lng=${lng}`, null, adminToken);
  console.log(`\n校准完成：新建 ${created.length} 个 / 校准 ${updated} 个；当前在用点位 ${after.data.total} 个`);
  (after.data.list || []).forEach((p) => {
    console.log(`  - ${p.name}  (${p.lat}, ${p.lng})  距离校园中心 ${p.distance == null ? '?' : p.distance + 'm'}`);
  });
  console.log('\n回到小程序下拉刷新首页即可看到点位；切到「打卡」可直接走完整流程。');
})().catch((e) => {
  console.error('生成演示数据失败:', e.message);
  process.exit(1);
});
