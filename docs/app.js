(function () {
  'use strict';

  // =========================================================================
  // 1. Constants & Shared Schema (100% compatible with Android v1.1 & HTML v5)
  // =========================================================================
  const STORAGE_PRIMARY = 'warmcare_ios_primary_v11';
  const STORAGE_MIRROR = 'warmcare_ios_mirror_v11';
  const STORAGE_SNAPS = 'warmcare_ios_snapshots_v11';
  const STORAGE_THEME = 'warmcare_ios_theme';
  const STORAGE_INSTALL_DISMISSED = 'warmcare_ios_install_tip_dismissed';

  const WEEKDAYS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
  const SKIP_REASONS = ['身体不适', '发热', '白细胞偏低', '恶心乏力', '遵医嘱暂缓', '忘记服药'];
  const SYMPTOM_TAGS = ['精神良好', '食欲正常', '轻微乏力', '轻度恶心', '疼痛缓解佳', '有突破性疼痛', '睡眠安稳', '皮肤无过敏'];
  const PATCH_SITES = [
    '左胸 + 右胸（双侧胸前）',
    '左上臂 + 右上臂（双侧上臂）',
    '左肩背 + 右肩背（双侧肩背）',
    '左胸 + 左上臂',
    '右胸 + 右上臂',
    '左胸前平坦处',
    '右胸前平坦处',
    '左上臂外侧',
    '右上臂外侧',
    '左肩背部',
    '右肩背部'
  ];
  const SINGLE_PATCH_SITES = [
    '左胸前平坦处',
    '右胸前平坦处',
    '左上臂外侧',
    '右上臂外侧',
    '左肩背部',
    '右肩背部'
  ];
  const EXTRA_PATCH_DOSES_MG = [1.25, 2.5, 5];
  const EXTRA_PATCH_REASONS = [
    '换贴期疼痛加剧',
    '突破性疼痛',
    '遵医嘱临时加贴',
    '旧贴脱落补贴'
  ];
  const CHECKLIST_ITEMS = [
    '整理近两疗程全部血常规化验单',
    '携带近期影像检查片子或报告',
    '核对两疗程依托泊苷实际服药天数',
    '记录芬太尼镇痛效果与突破性疼痛次数',
    '清点剩余胶囊与透皮贴数量以便续方'
  ];

  const METRIC_WBC = '白细胞 (WBC)';
  const METRIC_ANC = '中性粒细胞 (ANC)';
  const METRIC_PLT = '血小板 (PLT)';
  const METRIC_HGB = '血红蛋白 (HGB)';
  const CORE_METRICS = [METRIC_WBC, METRIC_ANC, METRIC_PLT, METRIC_HGB];

  const KNOWN_SPECS = [
    { name: METRIC_WBC, unit: '×10⁹/L', lo: 3.5, hi: 9.5, aliases: ['白细胞计数', '白细胞总数', '白细胞数目', '白细胞测定', '白细胞', 'WBC'] },
    { name: METRIC_ANC, unit: '×10⁹/L', lo: 1.8, hi: 6.3, aliases: ['中性粒细胞绝对值', '中性粒细胞计数', '中性粒绝对值', '中性粒细胞数目', '中性粒细胞数', '中性细胞绝对值', '中性绝对值', 'NEUT#', 'NEU#', 'ANC', 'GRAN#'] },
    { name: '中性粒细胞% (NEUT%)', unit: '%', lo: 40, hi: 75, aliases: ['中性粒细胞百分比', '中性粒细胞分类值', '中性粒细胞比率', '中性粒细胞比值', '中性粒细胞比例', '中性粒细胞占比', '中性粒细胞百分率', '中性粒分类值', '中性细胞比率', 'NEUT%', 'NEU%', 'GR%'] },
    { name: '淋巴细胞绝对值 (LYM#)', unit: '×10⁹/L', lo: 1.1, hi: 3.2, aliases: ['淋巴细胞绝对值', '淋巴细胞计数', '淋巴细胞数目', '淋巴细胞数', 'LYMPH#', 'LYM#'] },
    { name: '淋巴细胞% (LYM%)', unit: '%', lo: 20, hi: 50, aliases: ['淋巴细胞百分比', '淋巴细胞分类值', '淋巴细胞比率', '淋巴细胞比值', '淋巴细胞比例', '淋巴细胞占比', '淋巴细胞百分率', 'LYMPH%', 'LYM%'] },
    { name: '单核细胞绝对值 (MONO#)', unit: '×10⁹/L', lo: 0.1, hi: 0.6, aliases: ['单核细胞绝对值', '单核细胞计数', '单核细胞数目', '单核细胞数', 'MONO#', 'MON#'] },
    { name: '单核细胞% (MONO%)', unit: '%', lo: 3, hi: 10, aliases: ['单核细胞百分比', '单核细胞分类值', '单核细胞比率', '单核细胞比值', '单核细胞比例', '单核细胞占比', '单核细胞百分率', 'MONO%', 'MON%'] },
    { name: '嗜酸性粒细胞绝对值 (EOS#)', unit: '×10⁹/L', lo: 0.02, hi: 0.52, aliases: ['嗜酸性粒细胞绝对值', '嗜酸性粒细胞计数', '嗜酸粒细胞绝对值', '嗜酸性粒细胞数目', '嗜酸细胞绝对值', 'EO#', 'EOS#'] },
    { name: '嗜酸性粒细胞% (EOS%)', unit: '%', lo: 0.4, hi: 8, aliases: ['嗜酸性粒细胞百分比', '嗜酸性粒细胞分类值', '嗜酸性粒细胞比率', '嗜酸性粒细胞比值', '嗜酸粒细胞百分比', '嗜酸粒细胞分类值', '嗜酸细胞比率', 'EO%', 'EOS%'] },
    { name: '嗜碱性粒细胞绝对值 (BASO#)', unit: '×10⁹/L', lo: 0, hi: 0.06, aliases: ['嗜碱性粒细胞绝对值', '嗜碱性粒细胞计数', '嗜碱粒细胞绝对值', '嗜碱性粒细胞数目', '嗜碱细胞绝对值', 'BASO#', 'BA#'] },
    { name: '嗜碱性粒细胞% (BASO%)', unit: '%', lo: 0, hi: 1, aliases: ['嗜碱性粒细胞百分比', '嗜碱性粒细胞分类值', '嗜碱性粒细胞比率', '嗜碱性粒细胞比值', '嗜碱粒细胞百分比', '嗜碱粒细胞分类值', '嗜碱细胞比率', 'BASO%', 'BA%'] },
    { name: '平均血红蛋白浓度 (MCHC)', unit: 'g/L', lo: 316, hi: 354, aliases: ['平均血红蛋白浓度', '平均红细胞血红蛋白浓度', '红细胞平均血红蛋白浓度', 'MCHC'] },
    { name: '平均血红蛋白量 (MCH)', unit: 'pg', lo: 27, hi: 34, aliases: ['平均血红蛋白含量', '平均血红蛋白量', '平均红细胞血红蛋白含量', 'MCH'] },
    { name: '平均红细胞体积 (MCV)', unit: 'fL', lo: 82, hi: 100, aliases: ['平均红细胞体积', '红细胞平均体积', 'MCV'] },
    { name: '红细胞分布宽度CV (RDW-CV)', unit: '%', lo: 11.6, hi: 14.8, aliases: ['红细胞分布宽度CV', '红细胞分布宽度变异系数', 'RDW-CV', 'RDWCV'] },
    { name: '红细胞分布宽度SD (RDW-SD)', unit: 'fL', lo: 37, hi: 54, aliases: ['红细胞分布宽度SD', '红细胞分布宽度标准差', 'RDW-SD', 'RDWSD'] },
    { name: '红细胞压积 (HCT)', unit: '%', lo: 35, hi: 45, aliases: ['红细胞压积', '红细胞比容', '血细胞比容', 'HCT'] },
    { name: METRIC_HGB, unit: 'g/L', lo: 115, hi: 150, aliases: ['血红蛋白浓度', '血红蛋白测定', '血红蛋白', '血色素', 'HGB', 'HB'] },
    { name: '红细胞 (RBC)', unit: '×10¹²/L', lo: 3.8, hi: 5.1, aliases: ['红细胞计数', '红细胞数目', '红细胞', 'RBC'] },
    { name: '血小板平均体积 (MPV)', unit: 'fL', lo: 7.4, hi: 12.5, aliases: ['平均血小板体积', '血小板平均体积', 'MPV'] },
    { name: '血小板分布宽度 (PDW)', unit: 'fL', lo: 9, hi: 17, aliases: ['血小板分布宽度', 'PDW'] },
    { name: '血小板压积 (血小板比容)', unit: '%', lo: 0.11, hi: 0.28, aliases: ['血小板压积', '血小板比容', '血小板比积'] },
    { name: '大血小板比率 (P-LCR)', unit: '%', lo: 13, hi: 43, aliases: ['大型血小板比率', '大血小板比率', 'P-LCR', 'PLCR'] },
    { name: METRIC_PLT, unit: '×10⁹/L', lo: 125, hi: 350, aliases: ['血小板计数', '血小板总数', '血小板数目', '血小板', 'PLT'] },
    { name: '超敏C反应蛋白 (hs-CRP)', unit: 'mg/L', lo: 0, hi: 10, aliases: ['超敏C反应蛋白', '超敏CRP', '全程C反应蛋白', 'hs-CRP', 'HS-CRP', 'hsCRP'] },
    { name: 'C反应蛋白 (CRP)', unit: 'mg/L', lo: 0, hi: 10, aliases: ['C反应蛋白', 'C-反应蛋白', 'CRP'] },
    { name: '降钙素原 (PCT)', unit: 'ng/mL', lo: 0, hi: 0.05, aliases: ['降钙素原', 'PCT'] },
    { name: 'D-二聚体 (D-Dimer)', unit: 'mg/L', lo: 0, hi: 0.5, aliases: ['D-二聚体', 'D二聚体', 'D-Dimer'] },
    { name: '纤维蛋白原 (FIB)', unit: 'g/L', lo: 2, hi: 4, aliases: ['纤维蛋白原', 'FIB'] },
    { name: '凝血酶原时间 (PT)', unit: 's', lo: 9.4, hi: 12.5, aliases: ['凝血酶原时间', 'PT'] },
    { name: '国际标准化比值 (INR)', unit: '', lo: 0.8, hi: 1.2, aliases: ['国际标准化比值', 'INR'] },
    { name: '活化部分凝血活酶时间 (APTT)', unit: 's', lo: 25, hi: 36.5, aliases: ['活化部分凝血活酶时间', '部分凝血活酶时间', 'APTT'] },
    { name: '谷丙转氨酶 (ALT)', unit: 'U/L', lo: 7, hi: 40, aliases: ['丙氨酸氨基转移酶', '谷丙转氨酶', 'ALT', 'GPT'] },
    { name: '谷草转氨酶 (AST)', unit: 'U/L', lo: 13, hi: 35, aliases: ['天门冬氨酸氨基转移酶', '天冬氨酸氨基转移酶', '谷草转氨酶', 'AST', 'GOT'] },
    { name: '直接胆红素 (DBIL)', unit: 'μmol/L', lo: 0, hi: 6.8, aliases: ['直接胆红素', '结合胆红素', 'DBIL', 'D-BIL'] },
    { name: '间接胆红素 (IBIL)', unit: 'μmol/L', lo: 0, hi: 14, aliases: ['间接胆红素', '非结合胆红素', 'IBIL', 'I-BIL'] },
    { name: '总胆红素 (TBIL)', unit: 'μmol/L', lo: 0, hi: 21, aliases: ['总胆红素', 'TBIL', 'T-BIL'] },
    { name: '白球比 (A/G)', unit: '', lo: 1.2, hi: 2.4, aliases: ['白球比', '白蛋白/球蛋白', 'A/G'] },
    { name: '球蛋白 (GLB)', unit: 'g/L', lo: 20, hi: 40, aliases: ['血清球蛋白', '球蛋白', 'GLB'] },
    { name: '白蛋白 (ALB)', unit: 'g/L', lo: 40, hi: 55, aliases: ['血清白蛋白', '白蛋白', 'ALB'] },
    { name: '总蛋白 (TP)', unit: 'g/L', lo: 65, hi: 85, aliases: ['血清总蛋白', '总蛋白', 'TP'] },
    { name: '碱性磷酸酶 (ALP)', unit: 'U/L', lo: 35, hi: 100, aliases: ['碱性磷酸酶', 'ALP'] },
    { name: '谷氨酰转移酶 (GGT)', unit: 'U/L', lo: 7, hi: 45, aliases: ['谷氨酰转移酶', '谷氨酰转肽酶', 'GGT'] },
    { name: '乳酸脱氢酶 (LDH)', unit: 'U/L', lo: 120, hi: 250, aliases: ['乳酸脱氢酶', 'LDH'] },
    { name: '估算肾小球滤过率 (eGFR)', unit: 'mL/min', lo: 90, hi: 150, aliases: ['估算肾小球滤过率', '肾小球滤过率', 'eGFR'] },
    { name: '肌酐 (CREA)', unit: 'μmol/L', lo: 41, hi: 81, aliases: ['血清肌酐', '血肌酐', '肌酐', 'CREA', 'Cr'] },
    { name: '尿素 (UREA)', unit: 'mmol/L', lo: 2.6, hi: 7.5, aliases: ['尿素氮', '血尿素', '尿素', 'UREA', 'BUN'] },
    { name: '尿酸 (UA)', unit: 'μmol/L', lo: 155, hi: 357, aliases: ['血尿酸', '尿酸', 'UA'] },
    { name: '血钾 (K)', unit: 'mmol/L', lo: 3.5, hi: 5.3, aliases: ['血清钾', '钾离子', '血钾', '钾', 'K+'] },
    { name: '血钠 (Na)', unit: 'mmol/L', lo: 137, hi: 147, aliases: ['血清钠', '钠离子', '血钠', '钠', 'Na+'] },
    { name: '血钙 (Ca)', unit: 'mmol/L', lo: 2.11, hi: 2.52, aliases: ['血清钙', '钙离子', '血钙', '总钙', 'Ca'] },
    { name: '血氯 (Cl)', unit: 'mmol/L', lo: 99, hi: 110, aliases: ['血清氯', '氯离子', '血氯', '氯', 'Cl-'] },
    { name: '血糖 (GLU)', unit: 'mmol/L', lo: 3.9, hi: 6.1, aliases: ['空腹血糖', '葡萄糖', '血糖', 'GLU'] },
    { name: '癌胚抗原 (CEA)', unit: 'ng/mL', lo: 0, hi: 5, aliases: ['癌胚抗原', 'CEA'] },
    { name: '神经元特异性烯醇化酶 (NSE)', unit: 'ng/mL', lo: 0, hi: 16.3, aliases: ['神经元特异性烯醇化酶', '烯醇化酶', 'NSE'] },
    { name: '胃泌素释放肽前体 (ProGRP)', unit: 'pg/mL', lo: 0, hi: 69.2, aliases: ['胃泌素释放肽前体', 'ProGRP'] },
    { name: '细胞角蛋白19片段 (CYFRA21-1)', unit: 'ng/mL', lo: 0, hi: 3.3, aliases: ['细胞角蛋白19片段', 'CYFRA21-1', 'CYFRA211'] },
    { name: '糖类抗原125 (CA125)', unit: 'U/mL', lo: 0, hi: 35, aliases: ['糖类抗原125', 'CA125', 'CA-125'] },
    { name: '鳞状细胞癌抗原 (SCC)', unit: 'ng/mL', lo: 0, hi: 1.5, aliases: ['鳞状细胞癌抗原', 'SCC'] }
  ];

  const HEADER_NOISE = ['姓名', '性别', '年龄', '科室', '病区', '床号', '样本号', '条码', '申请医生', '检验者', '审核者', '打印时间', '采样时间', '报告时间', '门诊号', '住院号', '临床诊断', '检验报告单', '仅对本次', '项目名称', '标本类型', '报告解读', '查看历史'];
  const FORBIDDEN_NAME_PREFIXES = ['参考值', '参考范围', '参考区间', '正常值', '正常范围', '参考', '检验结果', '检测结果', '结果', '单位', '提示', '状态', '异常', '男', '女', '成人', '儿童', '项目', '指标'];

  // =========================================================================
  // 2. Date & Helper Utilities
  // =========================================================================
  function pad2(n) { return String(n).padStart(2, '0'); }
  function formatDate(d) { return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`; }
  function parseDate(s) {
    const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(s || '').trim());
    if (!m) { const now = new Date(); return new Date(now.getFullYear(), now.getMonth(), now.getDate()); }
    return new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]));
  }
  function isValidDateKey(s) { return /^\d{4}-\d{2}-\d{2}$/.test(String(s || '').trim()); }
  function getTodayStr() { return formatDate(new Date()); }
  function getNowHM() { const d = new Date(); return `${pad2(d.getHours())}:${pad2(d.getMinutes())}`; }
  function addDays(dateStr, days) {
    const d = parseDate(dateStr);
    d.setDate(d.getDate() + days);
    return formatDate(d);
  }
  function diffDays(a, b) {
    const da = parseDate(a), db = parseDate(b);
    return Math.round((Date.UTC(db.getFullYear(), db.getMonth(), db.getDate()) - Date.UTC(da.getFullYear(), da.getMonth(), da.getDate())) / 86400000);
  }
  function formatShortMD(s) { const d = parseDate(s); return `${d.getMonth() + 1}/${d.getDate()}`; }
  function formatChineseMDW(s) { const d = parseDate(s); return `${d.getMonth() + 1}月${d.getDate()}日 (${WEEKDAYS[d.getDay()]})`; }
  function getNaturalWeekMonday(s) {
    const d = parseDate(s);
    const dow = d.getDay();
    d.setDate(d.getDate() + (dow === 0 ? -6 : 1 - dow));
    return formatDate(d);
  }
  function fmtMetric(v) {
    if (v === null || v === undefined || Number.isNaN(Number(v))) return '';
    const n = Number(v);
    return Number.isInteger(n) ? String(n) : Number(n.toFixed(2)).toString();
  }
  function escHtml(str) {
    return String(str || '').replace(/[&<>"']/g, (ch) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch]));
  }
  function fnv1a(str) {
    let h = 0x811c9dc5;
    for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 0x01000193); }
    return (h >>> 0).toString(16).padStart(8, '0');
  }

  // =========================================================================
  // 3. State Model & Dual-Slot Self-Healing Storage + Time Machine
  // =========================================================================
  function createEmptyDay() {
    return {
      capsules: [false, false, false, false],
      capsuleTimes: ['', '', '', ''],
      etoposideSkipped: false,
      etoposideSkipReason: '',
      patches: [false, false],
      patchTimes: ['', ''],
      patchSite: '',
      extraPatches: [],
      bloodTest: false,
      bloodTime: '',
      bloodNotes: '',
      wbc: null,
      anc: null,
      plt: null,
      hgb: null,
      painScore: null,
      labMetrics: [],
      symptoms: [],
      note: ''
    };
  }

  function createDefaultState() {
    return {
      version: 5,
      appSource: 'WarmCareMeds-iOS-PWA-v1.4',
      dataRevision: '2026-11-27-v5-offline-fast',
      updatedAt: Date.now(),
      cycle1Start: '2026-11-25',
      cycle2StartCustom: '',
      etoposideReminderTime: '20:00',
      followUpCompleted: false,
      followUpDate: '',
      followUpTargetCustom: '',
      followUpChecklistCsv: '',
      dailyRecords: {
        '2026-11-25': {
          ...createEmptyDay(),
          capsules: [true, true, true, true],
          capsuleTimes: ['20:00', '20:00', '20:00', '20:00'],
          patches: [true, true],
          patchTimes: ['已贴', '已贴'],
          patchSite: '左胸 + 右胸（双侧胸前）',
          bloodTest: true,
          bloodTime: '已检',
          note: '11月25日第1天服依托泊苷4粒；芬太尼贴2片（周六11月28日换贴）；本周第1次血检。'
        },
        '2026-11-26': {
          ...createEmptyDay(),
          capsules: [true, true, true, true],
          capsuleTimes: ['20:00', '20:00', '20:00', '20:00']
        }
      }
    };
  }

  function normalizeRecord(r) {
    const base = createEmptyDay();
    if (!r || typeof r !== 'object') return base;
    const capsules = Array.isArray(r.capsules) && r.capsules.length === 4 ? r.capsules.map(Boolean) : [false, false, false, false];
    const capsuleTimes = Array.isArray(r.capsuleTimes) && r.capsuleTimes.length === 4 ? r.capsuleTimes.map((t) => String(t || '')) : ['', '', '', ''];
    const patches = Array.isArray(r.patches) && r.patches.length === 2 ? r.patches.map(Boolean) : [false, false];
    const patchTimes = Array.isArray(r.patchTimes) && r.patchTimes.length === 2 ? r.patchTimes.map((t) => String(t || '')) : ['', ''];
    const extraPatches = Array.isArray(r.extraPatches)
      ? r.extraPatches.filter((p) => p && typeof p === 'object').map((p, idx) => {
          const dose = Number(p.doseMg);
          const time = String(p.time || '');
          const site = String(p.site || '');
          const reason = String(p.reason || '');
          const cleanDose = (!Number.isNaN(dose) && dose > 0) ? dose : 2.5;
          return {
            id: String(p.id || `ep_legacy_${idx}_${time}_${cleanDose}`),
            time,
            doseMg: cleanDose,
            site,
            reason,
            removed: Boolean(p.removed),
            removedAt: String(p.removedAt || '')
          };
        })
      : [];
    const rawLabs = Array.isArray(r.labMetrics) ? r.labMetrics : [];
    const labMap = new Map();
    rawLabs.forEach((m) => {
      if (!m || !m.metricName) return;
      labMap.set(String(m.metricName).trim(), {
        metricName: String(m.metricName).trim(),
        value: m.notApplicable ? null : (m.value !== null && m.value !== undefined && !Number.isNaN(Number(m.value)) ? Number(m.value) : null),
        notApplicable: Boolean(m.notApplicable),
        unit: String(m.unit || ''),
        refLow: m.refLow !== null && m.refLow !== undefined && !Number.isNaN(Number(m.refLow)) ? Number(m.refLow) : null,
        refHigh: m.refHigh !== null && m.refHigh !== undefined && !Number.isNaN(Number(m.refHigh)) ? Number(m.refHigh) : null,
        refText: String(m.refText || ''),
        refFromReport: Boolean(m.refFromReport),
        flag: String(m.flag || '')
      });
    });

    const wbc = r.wbc !== null && r.wbc !== undefined && !Number.isNaN(Number(r.wbc)) ? Number(r.wbc) : null;
    const anc = r.anc !== null && r.anc !== undefined && !Number.isNaN(Number(r.anc)) ? Number(r.anc) : null;
    const plt = r.plt !== null && r.plt !== undefined && !Number.isNaN(Number(r.plt)) ? Number(r.plt) : null;
    const hgb = r.hgb !== null && r.hgb !== undefined && !Number.isNaN(Number(r.hgb)) ? Number(r.hgb) : null;

    if (wbc !== null && !labMap.has(METRIC_WBC)) labMap.set(METRIC_WBC, { metricName: METRIC_WBC, value: wbc, notApplicable: false, unit: '×10⁹/L', refLow: 3.5, refHigh: 9.5, flag: wbc < 3.5 ? 'L' : wbc > 9.5 ? 'H' : '' });
    if (anc !== null && !labMap.has(METRIC_ANC)) labMap.set(METRIC_ANC, { metricName: METRIC_ANC, value: anc, notApplicable: false, unit: '×10⁹/L', refLow: 1.8, refHigh: 6.3, flag: anc < 1.8 ? 'L' : anc > 6.3 ? 'H' : '' });
    if (plt !== null && !labMap.has(METRIC_PLT)) labMap.set(METRIC_PLT, { metricName: METRIC_PLT, value: plt, notApplicable: false, unit: '×10⁹/L', refLow: 125, refHigh: 350, flag: plt < 125 ? 'L' : plt > 350 ? 'H' : '' });
    if (hgb !== null && !labMap.has(METRIC_HGB)) labMap.set(METRIC_HGB, { metricName: METRIC_HGB, value: hgb, notApplicable: false, unit: 'g/L', refLow: 115, refHigh: 150, flag: hgb < 115 ? 'L' : hgb > 150 ? 'H' : '' });

    const labMetrics = Array.from(labMap.values());
    const anyCap = capsules.some(Boolean);
    return {
      capsules,
      capsuleTimes,
      etoposideSkipped: anyCap ? false : Boolean(r.etoposideSkipped),
      etoposideSkipReason: anyCap ? '' : String(r.etoposideSkipReason || ''),
      patches,
      patchTimes,
      patchSite: String(r.patchSite || ''),
      extraPatches,
      bloodTest: Boolean(r.bloodTest) || labMetrics.length > 0,
      bloodTime: String(r.bloodTime || ''),
      bloodNotes: String(r.bloodNotes || ''),
      wbc: labMap.get(METRIC_WBC) && !labMap.get(METRIC_WBC).notApplicable ? labMap.get(METRIC_WBC).value : wbc,
      anc: labMap.get(METRIC_ANC) && !labMap.get(METRIC_ANC).notApplicable ? labMap.get(METRIC_ANC).value : anc,
      plt: labMap.get(METRIC_PLT) && !labMap.get(METRIC_PLT).notApplicable ? labMap.get(METRIC_PLT).value : plt,
      hgb: labMap.get(METRIC_HGB) && !labMap.get(METRIC_HGB).notApplicable ? labMap.get(METRIC_HGB).value : hgb,
      painScore: r.painScore !== null && r.painScore !== undefined && !Number.isNaN(Number(r.painScore)) ? Math.max(0, Math.min(10, Number(r.painScore))) : null,
      labMetrics,
      symptoms: Array.isArray(r.symptoms) ? r.symptoms.map(String).filter(Boolean) : [],
      note: String(r.note || '')
    };
  }

  function normalizeState(raw) {
    const base = createDefaultState();
    if (!raw || typeof raw !== 'object') return base;
    if (typeof raw.payload === 'string' && !raw.dailyRecords) {
      try { raw = JSON.parse(raw.payload); } catch (_) { return base; }
    }
    const out = {
      version: 5,
      appSource: 'WarmCareMeds-iOS-PWA-v1.4',
      dataRevision: '2026-11-27-v5-offline-fast',
      updatedAt: typeof raw.updatedAt === 'number' ? raw.updatedAt : Date.now(),
      cycle1Start: isValidDateKey(raw.cycle1Start) ? raw.cycle1Start : base.cycle1Start,
      cycle2StartCustom: isValidDateKey(raw.cycle2StartCustom) ? raw.cycle2StartCustom : '',
      etoposideReminderTime: /^\d{1,2}:\d{2}$/.test(raw.etoposideReminderTime || '') ? raw.etoposideReminderTime : '20:00',
      followUpCompleted: Boolean(raw.followUpCompleted),
      followUpDate: String(raw.followUpDate || ''),
      followUpTargetCustom: isValidDateKey(raw.followUpTargetCustom) ? raw.followUpTargetCustom : '',
      followUpChecklistCsv: String(raw.followUpChecklistCsv || ''),
      dailyRecords: {}
    };
    const recs = raw.dailyRecords && typeof raw.dailyRecords === 'object' ? raw.dailyRecords : {};
    Object.keys(recs).forEach((dk) => {
      if (!isValidDateKey(dk)) return;
      out.dailyRecords[dk] = normalizeRecord(recs[dk]);
    });
    return out;
  }

  const Store = {
    readEnv(key) {
      try {
        const s = localStorage.getItem(key);
        if (!s) return null;
        const env = JSON.parse(s);
        if (!env || typeof env.payload !== 'string' || fnv1a(env.payload) !== env.checksum) return null;
        return JSON.parse(env.payload);
      } catch (_) { return null; }
    },
    writeEnv(key, obj) {
      try {
        const payload = JSON.stringify(obj);
        localStorage.setItem(key, JSON.stringify({ checksum: fnv1a(payload), savedAt: Date.now(), payload }));
      } catch (_) {}
    },
    load() {
      const p = this.readEnv(STORAGE_PRIMARY);
      const m = this.readEnv(STORAGE_MIRROR);
      let chosen = null;
      if (p && m) chosen = (p.updatedAt || 0) >= (m.updatedAt || 0) ? p : m;
      else chosen = p || m || createDefaultState();
      const norm = normalizeState(chosen);
      this.writeEnv(STORAGE_PRIMARY, norm);
      this.writeEnv(STORAGE_MIRROR, norm);
      return norm;
    },
    save(reason) {
      appState.updatedAt = Date.now();
      this.writeEnv(STORAGE_PRIMARY, appState);
      this.writeEnv(STORAGE_MIRROR, appState);
      try {
        const list = this.getSnapshots();
        list.unshift({ id: `s_${Date.now()}`, ts: Date.now(), reason: reason || '自动保存', payload: JSON.stringify(appState) });
        localStorage.setItem(STORAGE_SNAPS, JSON.stringify(list.slice(0, 20)));
      } catch (_) {}
    },
    getSnapshots() {
      try {
        const raw = JSON.parse(localStorage.getItem(STORAGE_SNAPS) || '[]');
        return Array.isArray(raw) ? raw : [];
      } catch (_) { return []; }
    }
  };

  // =========================================================================
  // 4. Clinical Schedule Engine (Identical to Android CareScheduleEngine.kt)
  // =========================================================================
  function hasNearbyLaterResumption(dateStr, boundaryExcl) {
    for (let off = 1; off <= 10; off++) {
      const cand = addDays(dateStr, off);
      if (boundaryExcl && cand >= boundaryExcl) break;
      const r = appState.dailyRecords[cand];
      if (r && r.capsules && r.capsules.some(Boolean)) return true;
    }
    return false;
  }

  function walkCycleMedDays(startStr, boundaryExcl) {
    const medDates = [];
    const skippedSet = new Set();
    let cursor = startStr;
    let steps = 0;
    while (medDates.length < 5 && steps < 90) {
      const rec = appState.dailyRecords[cursor];
      const hasTaken = Boolean(rec && rec.capsules && rec.capsules.some(Boolean));
      const explicitSkip = Boolean(rec && rec.etoposideSkipped) && !hasTaken;
      const autoSkip = !hasTaken && !explicitSkip && hasNearbyLaterResumption(cursor, boundaryExcl);
      if (explicitSkip || autoSkip) skippedSet.add(cursor);
      else medDates.push(cursor);
      cursor = addDays(cursor, 1);
      steps++;
    }
    while (medDates.length < 5) { medDates.push(cursor); cursor = addDays(cursor, 1); }
    const medEnd = medDates[medDates.length - 1];
    const cycleEnd = addDays(medEnd, 16);
    return { medDates, skippedSet, medEnd, cycleEnd };
  }

  function getCycleSchedule() {
    const c1Start = appState.cycle1Start || '2026-11-25';
    const customC2 = isValidDateKey(appState.cycle2StartCustom) ? appState.cycle2StartCustom : '';
    const c1 = walkCycleMedDays(c1Start, customC2 || null);
    const c2Start = customC2 || addDays(c1.cycleEnd, 1);
    const c2 = walkCycleMedDays(c2Start, null);
    const defaultFollowUpDue = addDays(c2.cycleEnd, 1);
    const isFollowUpCustom = isValidDateKey(appState.followUpTargetCustom);
    const effectiveFollowUpDue = isFollowUpCustom ? appState.followUpTargetCustom : defaultFollowUpDue;
    return {
      c1Start, c1MedDates: c1.medDates, c1Skipped: c1.skippedSet, c1MedEnd: c1.medEnd, c1End: c1.cycleEnd, c1DelayDays: c1.skippedSet.size,
      c2Start, c2MedDates: c2.medDates, c2Skipped: c2.skippedSet, c2MedEnd: c2.medEnd, c2End: c2.cycleEnd, c2DelayDays: c2.skippedSet.size,
      totalDelayDays: c1.skippedSet.size + c2.skippedSet.size,
      defaultFollowUpDue, effectiveFollowUpDue, isFollowUpCustom
    };
  }

  function getEtoposideDayRole(dateStr, sch) {
    const rec = appState.dailyRecords[dateStr];
    const skipReason = (rec && rec.etoposideSkipReason) || '';
    if (sch.c1Skipped.has(dateStr)) return { inCycle: true, cycle: 1, isMedDay: false, isSkippedDay: true, skipReason, medDayIndex: 0, restDayIndex: 0, label: '第一疗程 · 未按时服用（疗程顺延）', shortBadge: '暂缓' };
    const i1 = sch.c1MedDates.indexOf(dateStr);
    if (i1 >= 0) return { inCycle: true, cycle: 1, isMedDay: true, isSkippedDay: false, skipReason: '', medDayIndex: i1 + 1, restDayIndex: 0, label: `第一疗程 服药D${i1 + 1}/5`, shortBadge: `服药D${i1 + 1}` };
    if (dateStr > sch.c1MedEnd && dateStr <= sch.c1End) {
      const rIdx = diffDays(sch.c1MedEnd, dateStr);
      return { inCycle: true, cycle: 1, isMedDay: false, isSkippedDay: false, skipReason: '', medDayIndex: 0, restDayIndex: rIdx, label: `第一疗程 休息D${rIdx}/16`, shortBadge: `休D${rIdx}` };
    }
    if (sch.c2Skipped.has(dateStr)) return { inCycle: true, cycle: 2, isMedDay: false, isSkippedDay: true, skipReason, medDayIndex: 0, restDayIndex: 0, label: '第二疗程 · 未按时服用（疗程顺延）', shortBadge: '暂缓' };
    const i2 = sch.c2MedDates.indexOf(dateStr);
    if (i2 >= 0) return { inCycle: true, cycle: 2, isMedDay: true, isSkippedDay: false, skipReason: '', medDayIndex: i2 + 1, restDayIndex: 0, label: `第二疗程 服药D${i2 + 1}/5`, shortBadge: `服药D${i2 + 1}` };
    if (dateStr > sch.c2MedEnd && dateStr <= sch.c2End) {
      const rIdx = diffDays(sch.c2MedEnd, dateStr);
      return { inCycle: true, cycle: 2, isMedDay: false, isSkippedDay: false, skipReason: '', medDayIndex: 0, restDayIndex: rIdx, label: `第二疗程 休息D${rIdx}/16`, shortBadge: `休D${rIdx}` };
    }
    if (dateStr < sch.c1Start) return { inCycle: false, cycle: 0, isMedDay: false, isSkippedDay: false, skipReason: '', medDayIndex: 0, restDayIndex: 0, label: '疗程开始前', shortBadge: '疗程前' };
    if (dateStr > sch.c1End && dateStr < sch.c2Start) return { inCycle: false, cycle: 0, isMedDay: false, isSkippedDay: false, skipReason: '', medDayIndex: 0, restDayIndex: 0, label: '疗程间隔顺延', shortBadge: '间隔期' };
    return { inCycle: false, cycle: 0, isMedDay: false, isSkippedDay: false, skipReason: '', medDayIndex: 0, restDayIndex: 0, label: '两疗程结束 · 待复诊', shortBadge: '复诊期' };
  }

  function findUnrecordedPastMedDates(today, sch) {
    const list = (today >= sch.c1Start && today <= sch.c1End) ? sch.c1MedDates
      : (today >= sch.c2Start && today <= sch.c2End) ? sch.c2MedDates : [];
    return list.filter((d) => {
      if (d >= today) return false;
      const r = appState.dailyRecords[d];
      return !(r && r.capsules && r.capsules.some(Boolean)) && !(r && r.etoposideSkipped);
    });
  }

  function recommendNextSite(lastSite) {
    const rot = ['左胸 + 右胸（双侧胸前）', '左上臂 + 右上臂（双侧上臂）', '左肩背 + 右肩背（双侧肩背）'];
    if (!lastSite) return rot[0];
    const idx = rot.indexOf(lastSite);
    if (idx >= 0) return rot[(idx + 1) % rot.length];
    if (lastSite.includes('胸')) return rot[1];
    if (lastSite.includes('上臂')) return rot[2];
    return rot[0];
  }

  function getFentanylStatus(targetDate) {
    const rec = appState.dailyRecords[targetDate];
    const todayCnt = rec && rec.patches ? rec.patches.filter(Boolean).length : 0;
    const now = new Date();

    const calcRemainingHours = (dateStr, hm) => {
      const m = /^(\d{1,2}):(\d{2})$/.exec(hm || '');
      if (!m) return null;
      const d = parseDate(dateStr);
      d.setHours(Number(m[1]), Number(m[2]), 0, 0);
      const dueMs = d.getTime() + 72 * 3600 * 1000;
      return Math.floor((dueMs - now.getTime()) / 3600000);
    };

    if (todayCnt > 0) {
      const hm = (rec.patchTimes || []).find((t) => /^\d{1,2}:\d{2}$/.test(t || '')) || '';
      return {
        stage: 'applied_today', appliedCount: todayCnt, lastDate: targetDate, lastTime: hm, lastSite: rec.patchSite || '',
        nextDate: addDays(targetDate, 3), remainingHours: calcRemainingHours(targetDate, hm), dayIndex: 1,
        badgeText: todayCnt === 2 ? '今日已换贴 2/2片' : `今日已贴 ${todayCnt}/2片`,
        shortText: `贴${todayCnt}/2`, recommendedSite: recommendNextSite(rec.patchSite || '')
      };
    }

    const keys = Object.keys(appState.dailyRecords).filter((k) => k < targetDate).sort().reverse();
    let last = null;
    for (const k of keys) {
      const r = appState.dailyRecords[k];
      if (r && r.patches && r.patches.some(Boolean)) { last = { date: k, rec: r }; break; }
    }
    if (!last) {
      return { stage: 'none', appliedCount: 0, lastDate: '', lastTime: '', lastSite: '', nextDate: '', remainingHours: null, dayIndex: 0, badgeText: '待首次贴敷', shortText: '', recommendedSite: recommendNextSite('') };
    }
    const hm = (last.rec.patchTimes || []).find((t) => /^\d{1,2}:\d{2}$/.test(t || '')) || '';
    const gap = diffDays(last.date, targetDate);
    const nextDate = addDays(last.date, 3);
    const remH = calcRemainingHours(last.date, hm);
    const recSite = recommendNextSite(last.rec.patchSite || '');
    if (gap === 1) return { stage: 'wearing', appliedCount: 0, lastDate: last.date, lastTime: hm, lastSite: last.rec.patchSite || '', nextDate, remainingHours: remH, dayIndex: 2, badgeText: '贴敷中 · 第2/3天', shortText: '贴D2', recommendedSite: recSite };
    if (gap === 2) return { stage: 'wearing', appliedCount: 0, lastDate: last.date, lastTime: hm, lastSite: last.rec.patchSite || '', nextDate, remainingHours: remH, dayIndex: 3, badgeText: '贴敷中 · 第3/3天', shortText: '贴D3', recommendedSite: recSite };
    if (gap === 3) return { stage: 'due_today', appliedCount: 0, lastDate: last.date, lastTime: hm, lastSite: last.rec.patchSite || '', nextDate: targetDate, remainingHours: remH, dayIndex: 4, badgeText: hm ? `今日 ${hm} 换贴` : '今日到期换贴(满72h)', shortText: '换贴!', recommendedSite: recSite };
    return { stage: 'overdue', appliedCount: 0, lastDate: last.date, lastTime: hm, lastSite: last.rec.patchSite || '', nextDate, remainingHours: remH, dayIndex: gap + 1, badgeText: `已超期 ${gap - 3} 天未换贴`, shortText: '超期!', recommendedSite: recSite };
  }

  function mergeExtraPatches(existing, incoming) {
    const a = Array.isArray(existing) ? existing : [];
    const b = Array.isArray(incoming) ? incoming : [];
    if (!a.length) return b.map((x) => ({ ...x }));
    if (!b.length) return a.map((x) => ({ ...x }));
    const keyOf = (p) => (p.id && !String(p.id).startsWith('ep_legacy_'))
      ? p.id
      : `${p.time}|${p.doseMg}|${p.site}|${p.reason}`;
    const map = new Map();
    a.forEach((p) => map.set(keyOf(p), { ...p }));
    b.forEach((inc) => {
      const k = keyOf(inc);
      const old = map.get(k);
      if (!old) {
        map.set(k, { ...inc });
      } else {
        const removed = Boolean(old.removed || inc.removed);
        map.set(k, {
          ...old,
          time: inc.time || old.time,
          doseMg: inc.doseMg > 0 ? inc.doseMg : old.doseMg,
          site: inc.site || old.site,
          reason: (old.reason && inc.reason && old.reason !== inc.reason && !inc.reason.includes(old.reason) && !old.reason.includes(inc.reason))
            ? `${old.reason}；${inc.reason}`
            : (inc.reason || old.reason),
          removed,
          removedAt: removed ? (inc.removedAt || old.removedAt || '') : ''
        });
      }
    });
    return Array.from(map.values());
  }

  function getActiveExtraPatches(today) {
    const oldest = addDays(today, -5);
    const out = [];
    const now = new Date();
    Object.keys(appState.dailyRecords)
      .filter((d) => d >= oldest && d <= today)
      .sort()
      .reverse()
      .forEach((dk) => {
        const r = appState.dailyRecords[dk];
        (r.extraPatches || []).forEach((p) => {
          if (p.removed) return;
          const [hh, mm] = /^\d{1,2}:\d{2}$/.test(p.time || '') ? p.time.split(':').map(Number) : [20, 0];
          const [yy, mo, dd] = dk.split('-').map(Number);
          const applied = new Date(yy, mo - 1, dd, hh, mm, 0);
          const expire = new Date(applied.getTime() + 72 * 3600000);
          const remH = Math.floor((expire.getTime() - now.getTime()) / 3600000);
          if (remH >= -48) {
            out.push({ dateKey: dk, patch: p, expire, remainingHours: remH });
          }
        });
      });
    return out;
  }

  function getWeekBloodInfo(dateStr) {
    const monday = getNaturalWeekMonday(dateStr);
    const sunday = addDays(monday, 6);
    const datesDone = [];
    for (let i = 0; i < 7; i++) {
      const d = addDays(monday, i);
      if (appState.dailyRecords[d] && appState.dailyRecords[d].bloodTest) datesDone.push(d);
    }
    return { monday, sunday, count: datesDone.length, datesDone };
  }

  function computeStats(sch) {
    let c1 = 0, c2 = 0, d = sch.c1Start;
    while (d <= sch.c1End) { c1 += (appState.dailyRecords[d]?.capsules || []).filter(Boolean).length; d = addDays(d, 1); }
    d = sch.c2Start;
    while (d <= sch.c2End) { c2 += (appState.dailyRecords[d]?.capsules || []).filter(Boolean).length; d = addDays(d, 1); }
    const total = c1 + c2;
    const totalBlood = Object.values(appState.dailyRecords).filter((r) => r.bloodTest).length;
    const totalPatches = Object.values(appState.dailyRecords).filter((r) => (r.patches || []).some(Boolean)).length;
    const totalExtraPatches = Object.values(appState.dailyRecords).reduce((s, r) => s + ((r.extraPatches || []).length), 0);
    return { c1, c2, total, percent: Math.min(100, Math.round((total / 40) * 100)), totalBlood, totalPatches, totalExtraPatches };
  }

  function getAllMetricNames() {
    const set = new Set(CORE_METRICS);
    Object.values(appState.dailyRecords).forEach((r) => {
      (r.labMetrics || []).forEach((m) => { if (m && m.metricName) set.add(m.metricName); });
    });
    return Array.from(set);
  }

  // =========================================================================
  // 5. Hospital Lab Report Parser (Matches Android LabReportParser.kt)
  // =========================================================================
  function matchKnownSpec(text) {
    const upper = String(text || '').toUpperCase();
    for (const spec of KNOWN_SPECS) {
      for (const alias of spec.aliases) {
        if (alias === '白蛋白' && /[前红球脂糖角微铁肌]白蛋白/.test(text)) continue;
        if (alias === '血红蛋白' && /平均(?:红细胞)?血红蛋白/.test(text)) continue;
        if (alias === '血小板' && /(?:平均|大|大型)血小板|血小板(?:压积|比容|分布|平均)/.test(text)) continue;
        if (alias === '红细胞' && /平均红细胞|红细胞(?:分布|压积|比容|平均)/.test(text)) continue;
        if (alias === '球蛋白' && /[免疫微糖白]球蛋白|白球比/.test(text)) continue;
        const isShortAscii = /^[\x00-\x7F]{1,5}$/.test(alias);
        if (isShortAscii) {
          const esc = alias.toUpperCase().replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
          const re = new RegExp(`(?<![A-Z0-9])${esc}(?![A-Z0-9#%])`);
          if (re.test(upper)) return spec;
        } else if (upper.includes(alias.toUpperCase())) {
          return spec;
        }
      }
    }
    return null;
  }

  function normalizeUnit(u) {
    const t = String(u || '').trim();
    if (/^(?:×|\*|x)?\s*10\s*[\^°⁹]?\s*9\s*\/\s*[Ll1]$/i.test(t)) return '×10⁹/L';
    if (/^(?:×|\*|x)?\s*10\s*[\^°¹²]?\s*12\s*\/\s*[Ll1]$/i.test(t)) return '×10¹²/L';
    if (/^umol\/[l1]$/i.test(t)) return 'μmol/L';
    if (/^ug\/[l1]$/i.test(t)) return 'μg/L';
    if (/^mg\/[l1]$/i.test(t)) return 'mg/L';
    if (/^g\/[l1]$/i.test(t)) return 'g/L';
    if (/^mmol\/[l1]$/i.test(t)) return 'mmol/L';
    if (/^ng\/m[l1]$/i.test(t)) return 'ng/mL';
    if (/^pg\/m[l1]$/i.test(t)) return 'pg/mL';
    if (/^u\/[l1]$/i.test(t)) return 'U/L';
    return t;
  }

  function formatRefRange(lo, hi) {
    if (lo !== null && lo !== undefined && hi !== null && hi !== undefined && Number(lo) <= Number(hi)) {
      return `${fmtMetric(lo)}-${fmtMetric(hi)}`;
    }
    if (hi !== null && hi !== undefined) return `<${fmtMetric(hi)}`;
    if (lo !== null && lo !== undefined) return `>${fmtMetric(lo)}`;
    return '';
  }

  function normalizeOcrText(raw) {
    let s = String(raw || '')
      .replace(/　/g, ' ')
      .replace(/[０-９]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 0xFEE0))
      .replace(/[．。·•]/g, '.')
      .replace(/[－–—―~～]/g, '-')
      .replace(/％/g, '%')
      .replace(/[＜≤]/g, '<')
      .replace(/[＞≥]/g, '>')
      .replace(/／/g, '/')
      .replace(/：/g, ':')
      .replace(/（/g, '(')
      .replace(/）/g, ')');

    s = s.replace(/(\d)\s*,\s*(\d)/g, '$1.$2');
    // Fix broken OCR decimal spacing: "0. 4" -> "0.4", "0. 09" -> "0.09", "0. 1-0. 6" -> "0.1-0.6"
    for (let k = 0; k < 3; k++) {
      s = s.replace(/(?<![\d.])(\d{1,4})\s*\.\s+(\d{1,3})/g, '$1.$2');
      s = s.replace(/(?<![\d.])(\d{1,4})\s+\.\s*(\d{1,3})/g, '$1.$2');
    }
    s = s.replace(/(\d+(?:\.\d+)?)\s*-+\s*(\d+(?:\.\d+)?)/g, '$1-$2');
    s = s.replace(/(?:×|\*|x)?\s*10\s*[\^°⁹]?\s*9\s*\/\s*[Ll1]/gi, ' ×10⁹/L ');
    s = s.replace(/(?:×|\*|x)?\s*10\s*[\^°¹²]?\s*12\s*\/\s*[Ll1]/gi, ' ×10¹²/L ');
    s = s.replace(/(?<![A-Za-z])(m?g|u?g|μg|U|IU|umol|μmol|mmol|f)\s*\/\s*[l1](?![A-Za-z])/g, '$1/L');
    s = s.replace(/(?<![A-Za-z])([np]g)\s*\/\s*m[l1](?![A-Za-z])/gi, '$1/mL');
    s = s.replace(/(\d+(?:\.\d+)?)\s+%/g, '$1%');
    return s.replace(/[ \t]{2,}/g, '  ').trim();
  }

  function normalizeOcrMedicalText(raw) {
    let s = normalizeOcrText(raw);
    const pairs = [
      ['单枝细胞', '单核细胞'], ['单核细跑', '单核细胞'], ['单核细抱', '单核细胞'], ['单核细脃', '单核细胞'],
      ['嗜酸性拉细胞', '嗜酸性粒细胞'], ['嗜酸性粒细跑', '嗜酸性粒细胞'], ['嗜酸姓粒细胞', '嗜酸性粒细胞'], ['嗜酸性粒细抱', '嗜酸性粒细胞'],
      ['嗜碱性拉细胞', '嗜碱性粒细胞'], ['嗜碱性粒细跑', '嗜碱性粒细胞'], ['嗜碱姓粒细胞', '嗜碱性粒细胞'], ['嗜碱性粒细抱', '嗜碱性粒细胞'],
      ['中性拉细胞', '中性粒细胞'], ['中性粒细跑', '中性粒细胞'], ['中牲粒细胞', '中性粒细胞'], ['中性粒细抱', '中性粒细胞'],
      ['沐巴细胞', '淋巴细胞'], ['淋巴细跑', '淋巴细胞'], ['淋巴细抱', '淋巴细胞'],
      ['白细跑', '白细胞'], ['白细抱', '白细胞'], ['红细跑', '红细胞'], ['红细抱', '红细胞'],
      ['血红蛋自', '血红蛋白'], ['血小扳', '血小板'], ['分类位', '分类值'], ['绝対值', '绝对值'], ['绝对位', '绝对值'], ['绝对计数', '绝对值']
    ];
    for (const [bad, good] of pairs) {
      if (s.includes(bad)) s = s.split(bad).join(good);
    }
    return s;
  }

  function parseReferenceText(raw) {
    const s = normalizeOcrText(raw).trim();
    if (!s) return null;
    const rm = /(\d+(?:\.\d+)?)-(\d+(?:\.\d+)?)/.exec(s);
    if (rm) {
      const lo = Number(rm[1]), hi = Number(rm[2]);
      if (!Number.isNaN(lo) && !Number.isNaN(hi) && lo <= hi) {
        return { low: lo, high: hi, text: (s.includes('男') || s.includes('女')) ? s : `${rm[1]}-${rm[2]}` };
      }
      return null;
    }
    const um = /<\s*(\d+(?:\.\d+)?)/.exec(s);
    if (um) {
      const hi = Number(um[1]);
      if (!Number.isNaN(hi) && hi > 0) return { low: 0, high: hi, text: `<${um[1]}` };
    }
    const lm = />\s*(\d+(?:\.\d+)?)/.exec(s);
    if (lm) {
      const lo = Number(lm[1]);
      if (!Number.isNaN(lo) && lo >= 0) return { low: lo, high: null, text: `>${lm[1]}` };
    }
    return null;
  }

  function computeLabFlag(value, notApplicable, hintFlag, refLow, refHigh) {
    if (notApplicable || value === null || value === undefined || Number.isNaN(Number(value))) return '';
    const v = Number(value);
    if (refLow !== null && refHigh !== null && refLow <= refHigh) {
      if (v < refLow) return 'L';
      if (v > refHigh) return 'H';
      return '';
    }
    if (refHigh !== null && v > refHigh) return 'H';
    if (refLow !== null && v < refLow) return 'L';
    if (String(hintFlag || '').toUpperCase() === 'H' || String(hintFlag || '').includes('↑')) return 'H';
    if (String(hintFlag || '').toUpperCase() === 'L' || String(hintFlag || '').includes('↓')) return 'L';
    return '';
  }

  function evaluateNeedsReview(metricName, value, unit, refLow, refHigh, refFromReport) {
    if (value === null || value === undefined || Number.isNaN(Number(value))) return true;
    if (!matchKnownSpec(metricName)) return true;
    if (refLow !== null && refHigh !== null && refLow > refHigh) return true;
    if (unit === '%' && value > 100) return true;
    if (!refFromReport && refLow === null && refHigh === null) return true;
    return false;
  }

  function stripRefClauses(input) {
    let text = String(input || '');
    let parsedRef = null;
    const labeledRe = /(?:参考值|参考范围|参考区间|正常参考值|正常值|正常范围|参考标准)\s*:?\s*(?:(?:(?:男|女|成人|儿童)\s*:?\s*)?(?:\d+(?:\.\d+)?-\d+(?:\.\d+)?|[<>]\s*\d+(?:\.\d+)?)\s*[,，;；/]*\s*)+/g;

    const matches = text.match(labeledRe) || [];
    for (const seg of matches) {
      if (!parsedRef) parsedRef = parseReferenceText(seg);
    }
    text = text.replace(labeledRe, ' ');
    text = text.replace(/(?:参考值|参考范围|参考区间|正常参考值|正常值|正常范围|参考标准)\s*:?\s*(?:阴性|阳性|正常)?/g, ' ');

    const rangeAllRe = /(\d+(?:\.\d+)?)-(\d+(?:\.\d+)?)/g;
    if (!parsedRef) {
      let rm;
      while ((rm = rangeAllRe.exec(text)) !== null) {
        const lo = Number(rm[1]), hi = Number(rm[2]);
        if (!Number.isNaN(lo) && !Number.isNaN(hi) && lo <= hi) {
          parsedRef = { low: lo, high: hi, text: `${rm[1]}-${rm[2]}` };
          break;
        }
      }
    }
    if (!parsedRef) {
      const um = /<\s*(\d+(?:\.\d+)?)/.exec(text);
      if (um && Number(um[1]) > 0) parsedRef = { low: 0, high: Number(um[1]), text: `<${um[1]}` };
    }
    if (!parsedRef) {
      const lm = />\s*(\d+(?:\.\d+)?)/.exec(text);
      if (lm && Number(lm[1]) >= 0) parsedRef = { low: Number(lm[1]), high: null, text: `>${lm[1]}` };
    }

    text = text.replace(/(\d+(?:\.\d+)?)-(\d+(?:\.\d+)?)/g, ' ');
    text = text.replace(/[<>]\s*(\d+(?:\.\d+)?)/g, ' ');
    return { text: text.replace(/\s+/g, ' ').trim(), parsedRef };
  }

  function splitDualColumnRow(line) {
    const rangeRe = /(\d+(?:\.\d+)?)-(\d+(?:\.\d+)?)/g;
    const ranges = [];
    let m;
    while ((m = rangeRe.exec(line)) !== null) ranges.push({ start: m.index, end: m.index + m[0].length });
    if (ranges.length < 2 || (line.includes('男') && line.includes('女'))) return [line];

    const splitPts = [];
    for (let i = 0; i < ranges.length - 1; i++) {
      const afterFirst = ranges[i].end;
      const beforeSecond = ranges[i + 1].start;
      if (beforeSecond <= afterFirst) continue;
      const mid = line.slice(afterFirst, beforeSecond);
      const nextName = /\s+(?:\d{1,2}[.、\s]+)?([\u4e00-\u9fa5]{2,})/.exec(mid);
      if (nextName && !mid.slice(nextName.index).trim().startsWith('参考')) {
        splitPts.push(afterFirst + nextName.index);
      }
    }
    if (!splitPts.length) return [line];
    const parts = [];
    let prev = 0;
    for (const sp of splitPts) { parts.push(line.slice(prev, sp).trim()); prev = sp; }
    parts.push(line.slice(prev).trim());
    return parts.filter(Boolean);
  }

  function tryZipColumnarLines(lines, isHeader, isRefStart) {
    const unitOnlyRe = /^(?:×10[⁹¹²0-9]+\/L|g\/L|mg\/L|ug\/L|μg\/L|ng\/mL|pg\/mL|U\/L|U\/mL|IU\/L|μmol\/L|mmol\/L|mL\/min|fL|pg|%|s|秒)$/i;
    const bareColHeaderRe = /^(?:序号|代号|英文|缩写|项目|项目名称|检验项目|化验项目|指标|指标名称|结果|测定结果|检测结果|检验结果|数值|单位|参考值|参考范围|参考区间|正常参考值|正常值|正常范围|提示|标志|状态|异常)[:：]?$/;
    const content = lines.filter((l) => !isHeader(l) && !bareColHeaderRe.test(l.replace(/\s+/g, '')));
    if (content.length < 6) return lines;

    const names = [], vals = [], refs = [], units = [];
    let stage = 0;
    for (const l of content) {
      const stripped = l.replace(/(CYFRA\s*21-?1|CA\s*-?\s*\d{2,3}(?:-\d)?|IL-?\d+|B\d{1,2})/gi, '');
      const isPureName = !isRefStart(l) && ((matchKnownSpec(l) && !/\d/.test(stripped)) || (l.length >= 2 && l.length <= 18 && (l.match(/[\u4e00-\u9fa5]/g) || []).length >= 2 && !/\d/.test(l)));
      const isPureVal = /^\d{1,5}(?:\.\d{1,3})?\s*[↑↓HhLl*]?$/.test(l);
      const isPureRef = /^\d+(?:\.\d+)?-\d+(?:\.\d+)?$/.test(l) || /^[<>]\s*\d+(?:\.\d+)?$/.test(l) || (isRefStart(l) && /\d/.test(l));
      const isPureUnit = unitOnlyRe.test(l);
      if (stage === 0 && isPureName) names.push(l);
      else if ((stage === 0 || stage === 1) && isPureVal && names.length >= 3) { stage = 1; vals.push(l); }
      else if ((stage === 1 || stage === 2) && isPureRef && vals.length === names.length) { stage = 2; refs.push(l); }
      else if ((stage === 1 || stage === 2) && isPureUnit && vals.length === names.length) { stage = 2; units.push(l); }
      else return lines;
    }
    if (names.length < 3 || names.length !== vals.length) return lines;
    return names.map((n, i) => `${n}  ${vals[i]}${units.length === names.length ? '  ' + units[i] : ''}${refs.length === names.length ? '  参考值:' + refs[i] : ''}`);
  }

  function parseLabFromSpatialBoxes(boxes) {
    if (!boxes || !boxes.length) return { detectedDate: null, metrics: [], rawText: '' };
    const heights = boxes.map((b) => Math.max(1, b.bottom - b.top)).sort((a, b) => a - b);
    const medianH = Math.max(10, heights[Math.floor(heights.length / 2)]);
    const sorted = [...boxes].sort((a, b) => ((a.top + a.bottom) / 2) - ((b.top + b.bottom) / 2));

    const rows = [];
    for (const b of sorted) {
      const cy = (b.top + b.bottom) / 2;
      const match = rows.length ? rows[rows.length - 1] : null;
      if (match) {
        const rTop = match.reduce((s, x) => s + x.top, 0) / match.length;
        const rBot = match.reduce((s, x) => s + x.bottom, 0) / match.length;
        const overlap = Math.min(rBot, b.bottom) - Math.max(rTop, b.top);
        const minH = Math.max(1, Math.min(rBot - rTop, b.bottom - b.top));
        if (overlap / minH >= 0.38 || Math.abs(cy - (rTop + rBot) / 2) <= medianH * 0.52) {
          match.push(b);
          continue;
        }
      }
      rows.push([b]);
    }

    const lines = rows.map((row) => {
      const ord = row.sort((a, b) => a.left - b.left);
      let s = '';
      for (let i = 0; i < ord.length; i++) {
        const cur = String(ord[i].text || '').trim();
        if (!cur) continue;
        if (i > 0) {
          const prev = String(ord[i - 1].text || '').trim();
          const gap = ord[i].left - ord[i - 1].right;
          const glue = gap <= medianH * 0.5 && (/[.。·\-~<>]$/.test(prev) || /^[.\-%/]/.test(cur));
          s += glue ? '' : '  ';
        }
        s += cur;
      }
      return s;
    });
    return parseLabReportText(lines.join('\n'));
  }

  function parseLabReportText(rawText) {
    const rawLines = String(rawText || '').split(/\r?\n/).map((l) => normalizeOcrMedicalText(l)).filter(Boolean);
    const dateRe = /(202[4-9])\s*[-/.年]\s*(\d{1,2})\s*[-/.月]\s*(\d{1,2})/;
    let detectedDate = null;
    const pri = rawLines.filter((l) => /采样|报告|检验|送检|日期/.test(l)).concat(rawLines);
    for (const l of pri) {
      const m = dateRe.exec(l);
      if (m) { detectedDate = `${m[1]}-${pad2(m[2])}-${pad2(m[3])}`; break; }
    }

    const isHeader = (l) => HEADER_NOISE.some((k) => l.includes(k)) || dateRe.test(l);
    const isRefStart = (l) => /^\s*(?:参考值|参考范围|参考区间|正常参考值|正常值|正常范围|参考标准|参考)\s*:?/.test(l) ||
      /^\s*(?:男|女|成人|儿童)?\s*:?\s*\d+(?:\.\d+)?-\d+(?:\.\d+)?/.test(l);
    const hasRefWord = (l) => /(?:参考值|参考范围|参考区间|正常参考值|正常值|正常范围)/.test(l);
    const looksMissingVal = (l) => {
      if (isHeader(l) || isRefStart(l)) return false;
      const core = stripRefClauses(l).text;
      if (core.length < 2 || core.length > 26) return false;
      if ((core.match(/[\u4e00-\u9fa5]/g) || []).length < 2) return false;
      const cleaned = core.replace(/(CYFRA\s*21-?1|CA\s*-?\s*\d{2,3}(?:-\d)?|IL-?\d+|B\d{1,2})/gi, '').replace(/([\u4e00-\u9fa5A-Za-z])\d{1,3}(?=[\u4e00-\u9fa5A-Za-z])/g, '$1');
      return !/(?<![\d.])\d+(?:\.\d+)?/.test(cleaned);
    };
    const looksValCont = (l) => !isHeader(l) && !isRefStart(l) && /^\s*(?:[A-Za-z][A-Za-z0-9#%/-]{0,10}\s+)?\d{1,5}(?:\.\d{1,3})?/.test(l);

    const uncolumned = tryZipColumnarLines(rawLines, isHeader, isRefStart);

    // Stitch mobile 2-line / 3-line hospital cards
    const stitched = [];
    for (const l of uncolumned) {
      if (isRefStart(l)) {
        if (stitched.length && !isHeader(stitched[stitched.length - 1]) && !hasRefWord(stitched[stitched.length - 1])) {
          stitched[stitched.length - 1] = `${stitched[stitched.length - 1]}  ${l}`;
        }
        continue;
      }
      if (stitched.length && looksMissingVal(stitched[stitched.length - 1]) && looksValCont(l)) {
        stitched[stitched.length - 1] = `${stitched[stitched.length - 1]}  ${l}`;
        continue;
      }
      stitched.push(l);
    }

    const lines = stitched.flatMap(splitDualColumnRow);
    const unitRe = /(?:×|\*|x)?\s*10\s*[\^°⁹]?\s*9\s*\/\s*[Ll1]|(?:×|\*|x)?\s*10\s*[\^°¹²]?\s*12\s*\/\s*[Ll1]|×10[⁹¹²0-9]+\/L|g\/[Ll1]|mg\/[Ll1]|ug\/[Ll1]|μg\/[Ll1]|ng\/m[Ll1]|pg\/m[Ll1]|U\/[Ll1]|U\/m[Ll1]|IU\/[Ll1]|umol\/[Ll1]|μmol\/[Ll1]|mmol\/[Ll1]|m[Ll1]\/min|f[Ll1]|pg|%|s|秒/i;
    const seen = new Set();
    const metrics = [];

    for (const rawLine of lines) {
      if (rawLine.length < 3 || isHeader(rawLine) || isRefStart(rawLine)) continue;
      const line = rawLine.replace(/^\d{1,2}\s*[.、)\s]\s*(?=[\u4e00-\u9fa5A-Za-z])/, '');
      const unitM = unitRe.exec(line);
      const unitRaw = unitM ? unitM[0] : '';
      const { text: withoutRef, parsedRef } = stripRefClauses(line);
      if (!withoutRef) continue;
      const forVal = withoutRef.replace(new RegExp(unitRe.source, 'gi'), ' ').replace(/\s+/g, ' ').trim();

      const known = matchKnownSpec(forVal);
      const cleaned = forVal
        .replace(/(CYFRA\s*21-?1|CA\s*-?\s*\d{2,3}(?:-\d)?|IL-?\d+|CD\d+|Ig[GAMED]|B\d{1,2}|CK-?MB|T[34])/gi, ' ')
        .replace(/([\u4e00-\u9fa5A-Za-z])\d{1,3}(?:-\d{1,2})?(?=[\u4e00-\u9fa5A-Za-z])/g, '$1 ');

      const valRe = /(?<![\d.])(\d{1,5}(?:\.\d{1,3})?)\s*([↑↓HhLl*＋+－-]?)(?![\d.])/g;
      const cands = [];
      let m;
      while ((m = valRe.exec(cleaned)) !== null) cands.push(m);
      if (!cands.length) continue;

      const chosen = cands.find((c) => {
        const v = Number(c[1]);
        const prev = c.index > 0 ? cleaned[c.index - 1] : ' ';
        return v < 50000 && c.index > 0 && /[\s:|\t)\]]/.test(prev);
      }) || cands.find((c) => Number(c[1]) < 50000 && c.index > 0);
      if (!chosen) continue;

      const value = Number(chosen[1]);
      const sym = chosen[2] || '';
      const refFromReport = parsedRef !== null;
      let metricName, unit, lo, hi, refText;
      if (known) {
        metricName = known.name;
        unit = normalizeUnit(unitRaw || known.unit);
        lo = parsedRef ? parsedRef.low : known.lo;
        hi = parsedRef ? parsedRef.high : known.hi;
        refText = parsedRef ? parsedRef.text : formatRefRange(known.lo, known.hi);
      } else {
        const left = forVal.slice(0, Math.min(chosen.index, forVal.length)).replace(/[:|\[\]*↑↓]+$/, '').trim().replace(/\s+/g, ' ');
        const compactLeft = left.replace(/[\s:（）()\-]/g, '');
        if (!compactLeft || FORBIDDEN_NAME_PREFIXES.some((p) => compactLeft === p || compactLeft.startsWith(p))) continue;
        const hasCN = (left.match(/[\u4e00-\u9fa5]/g) || []).length >= 2;
        const hasEN = (left.match(/[A-Za-z]/g) || []).length >= 2;
        if ((!hasCN && !hasEN) || left.length > 26) continue;
        if (!unitRaw && !parsedRef) continue;
        metricName = left;
        unit = normalizeUnit(unitRaw);
        lo = parsedRef ? parsedRef.low : null;
        hi = parsedRef ? parsedRef.high : null;
        refText = parsedRef ? parsedRef.text : '';
      }

      if (seen.has(metricName)) continue;
      seen.add(metricName);
      const hintFlag = sym.includes('↑') || sym.toUpperCase() === 'H' || withoutRef.includes('↑') ? 'H'
        : (sym.includes('↓') || sym.toUpperCase() === 'L' || withoutRef.includes('↓') ? 'L' : '');
      const flag = computeLabFlag(value, false, hintFlag, lo, hi);
      const needsReview = evaluateNeedsReview(metricName, value, unit, lo, hi, refFromReport);

      metrics.push({ metricName, value, notApplicable: false, unit, refLow: lo, refHigh: hi, refText, refFromReport, flag, needsReview });
    }
    return { detectedDate, metrics, rawText: rawLines.join('\n') };
  }

  /**
   * 纸质化验单图片预处理（消除手机拍照阴影/泛黄/低对比度），显著提升 iPhone 端 Tesseract 识图率
   */
  async function preprocessReportImageForOcr(file) {
    let bitmap = null;
    try {
      if (typeof createImageBitmap === 'function') {
        bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' });
      }
    } catch (_) {}
    let srcW, srcH, drawSource;
    if (bitmap) {
      srcW = bitmap.width; srcH = bitmap.height; drawSource = bitmap;
    } else {
      const url = URL.createObjectURL(file);
      const img = await new Promise((resolve, reject) => {
        const el = new Image();
        el.onload = () => resolve(el);
        el.onerror = reject;
        el.src = url;
      });
      URL.revokeObjectURL(url);
      srcW = img.naturalWidth || img.width; srcH = img.naturalHeight || img.height; drawSource = img;
    }

    const maxSide = 1900;
    const scale = Math.min(1, maxSide / Math.max(srcW, srcH));
    const w = Math.max(1, Math.round(srcW * scale));
    const h = Math.max(1, Math.round(srcH * scale));

    const canvas = document.createElement('canvas');
    canvas.width = w; canvas.height = h;
    const ctx = canvas.getContext('2d', { willReadFrequently: true });
    ctx.drawImage(drawSource, 0, 0, w, h);
    if (bitmap && bitmap.close) bitmap.close();

    const imgData = ctx.getImageData(0, 0, w, h);
    const data = imgData.data;
    const lumas = new Float32Array(w * h);
    let lumaSum = 0;
    for (let i = 0, p = 0; i < data.length; i += 4, p++) {
      const l = data[i] * 0.299 + data[i + 1] * 0.587 + data[i + 2] * 0.114;
      lumas[p] = l;
      lumaSum += l;
    }
    const meanLuma = lumaSum / Math.max(1, lumas.length);

    if (meanLuma < 115) {
      // Dark-mode screenshot: invert to crisp dark text on white paper for Tesseract
      for (let p = 0; p < lumas.length; p++) {
        const c = Math.max(0, Math.min(255, Math.round(255 - lumas[p])));
        const idx = p * 4;
        data[idx] = c; data[idx + 1] = c; data[idx + 2] = c; data[idx + 3] = 255;
      }
      ctx.putImageData(imgData, 0, 0);
      return canvas;
    }

    // Build coarse illumination map (24x24 grid) to flatten shadows across paper sheet
    const grid = 24;
    const cellW = Math.max(1, Math.ceil(w / grid));
    const cellH = Math.max(1, Math.ceil(h / grid));
    const bgGrid = new Float32Array(grid * grid);
    for (let gy = 0; gy < grid; gy++) {
      for (let gx = 0; gx < grid; gx++) {
        let maxSamples = [];
        const y0 = gy * cellH, y1 = Math.min(h, y0 + cellH);
        const x0 = gx * cellW, x1 = Math.min(w, x0 + cellW);
        const step = Math.max(1, Math.floor(Math.min(cellW, cellH) / 6));
        for (let y = y0; y < y1; y += step) {
          for (let x = x0; x < x1; x += step) {
            maxSamples.push(lumas[y * w + x]);
          }
        }
        maxSamples.sort((a, b) => a - b);
        // 85th percentile approximates local white paper background even over dark text
        const bgVal = maxSamples.length ? maxSamples[Math.floor(maxSamples.length * 0.85)] : 220;
        bgGrid[gy * grid + gx] = Math.max(90, bgVal);
      }
    }

    for (let y = 0; y < h; y++) {
      const gy = Math.min(grid - 1, Math.floor(y / cellH));
      for (let x = 0; x < w; x++) {
        const gx = Math.min(grid - 1, Math.floor(x / cellW));
        const p = y * w + x;
        const norm = (lumas[p] / bgGrid[gy * grid + gx]) * 242;
        // Soft contrast curve keeping thin decimal dots intact (avoid aggressive binary clipping!)
        const v = norm < 155 ? Math.max(0, (norm - 40) * 1.15) : norm > 218 ? 255 : norm;
        const c = Math.max(0, Math.min(255, Math.round(v)));
        const idx = p * 4;
        data[idx] = c; data[idx + 1] = c; data[idx + 2] = c; data[idx + 3] = 255;
      }
    }
    ctx.putImageData(imgData, 0, 0);
    return canvas;
  }

  /**
   * 连续多张滚动/分页化验单截图智能追加与重叠行去重
   */
  function mergeLabDrafts(existing, incoming, sourceTag) {
    const result = existing.map((x) => ({ ...x }));
    let added = 0;
    let deduped = 0;
    for (const raw of incoming) {
      const sp = matchKnownSpec(raw.metricName);
      const canonical = sp ? sp.name : String(raw.metricName || '').trim();
      if (!canonical) continue;
      const item = { ...raw, metricName: canonical, sourceTag: raw.sourceTag || sourceTag };
      const idx = result.findIndex((x) => x.metricName.toLowerCase() === canonical.toLowerCase());
      if (idx < 0) {
        result.push(item);
        added++;
      } else {
        deduped++;
        const prev = result[idx];
        const preferNew = (prev.notApplicable || prev.value === null) && (!item.notApplicable && item.value !== null);
        const value = preferNew ? item.value : prev.value;
        const notApplicable = preferNew ? false : prev.notApplicable;
        const unit = prev.unit || item.unit || '';
        const preferRef = (!prev.refFromReport && item.refFromReport) || (!prev.refText && item.refText);
        const refLow = preferRef ? item.refLow : (prev.refLow !== null ? prev.refLow : item.refLow);
        const refHigh = preferRef ? item.refHigh : (prev.refHigh !== null ? prev.refHigh : item.refHigh);
        const refText = preferRef ? item.refText : (prev.refText || item.refText || '');
        const refFromReport = Boolean(prev.refFromReport || item.refFromReport);
        const flag = computeLabFlag(value, notApplicable, item.flag || prev.flag, refLow, refHigh);
        const needsReview = evaluateNeedsReview(canonical, value, unit, refLow, refHigh, refFromReport);
        result[idx] = { ...prev, value, notApplicable, unit, refLow, refHigh, refText, refFromReport, flag, needsReview };
      }
    }
    return { merged: result, added, deduped };
  }

  // =========================================================================
  // 6. iPhone Native Calendar (.ics) Exporter & Doctor Summary Poster
  // =========================================================================
  function exportIosCalendarIcs() {
    const sch = getCycleSchedule();
    const today = getTodayStr();
    const [remH, remM] = (appState.etoposideReminderTime || '20:00').split(':').map((n) => pad2(Number(n) || 0));
    const events = [];

    const fmtIcsDate = (dateStr, hh, mm) => `${dateStr.replace(/-/g, '')}T${hh}${mm}00`;
    const addEvt = (uid, start, end, summary, desc) => {
      events.push([
        'BEGIN:VEVENT',
        `UID:${uid}@warmcare.meds`,
        `DTSTAMP:${fmtIcsDate(today, '08', '00')}Z`,
        `DTSTART:${start}`,
        `DTEND:${end}`,
        `SUMMARY:${summary}`,
        `DESCRIPTION:${desc}`,
        'BEGIN:VALARM',
        'TRIGGER:-PT10M',
        'ACTION:DISPLAY',
        `DESCRIPTION:${summary}`,
        'END:VALARM',
        'END:VEVENT'
      ].join('\r\n'));
    };

    // Remaining Etoposide med days
    sch.c1MedDates.forEach((d, idx) => {
      if (d >= today) addEvt(`c1d${idx + 1}-${d}`, fmtIcsDate(d, remH, remM), fmtIcsDate(d, remH, pad2((Number(remM) + 20) % 60)), `暖程药记：依托泊苷 4粒 (一疗程D${idx + 1}/5)`, '温水整粒吞服 4 粒依托泊苷胶囊，服后记得在暖程药记打卡。');
    });
    sch.c2MedDates.forEach((d, idx) => {
      if (d >= today) addEvt(`c2d${idx + 1}-${d}`, fmtIcsDate(d, remH, remM), fmtIcsDate(d, remH, pad2((Number(remM) + 20) % 60)), `暖程药记：依托泊苷 4粒 (二疗程D${idx + 1}/5)`, '温水整粒吞服 4 粒依托泊苷胶囊，服后记得在暖程药记打卡。');
    });

    // Next 5 Fentanyl 72h changes
    const fen = getFentanylStatus(today);
    if (fen.nextDate) {
      const [fh, fm] = /^\d{1,2}:\d{2}$/.test(fen.lastTime) ? fen.lastTime.split(':').map((n) => pad2(Number(n))) : ['09', '00'];
      let curFen = fen.nextDate;
      for (let k = 0; k < 5; k++) {
        if (curFen >= today) {
          addEvt(`fen-${k}-${curFen}`, fmtIcsDate(curFen, fh, fm), fmtIcsDate(curFen, fh, pad2((Number(fm) + 20) % 60)), '暖程药记：更换芬太尼透皮贴 (2.5mg×2片)', '已满 72 小时，请揭除旧贴清洁皮肤后轮换部位贴敷 2 片新贴。');
        }
        curFen = addDays(curFen, 3);
      }
    }

    // Active temporary extra patches 72h removal reminders
    getActiveExtraPatches(today).forEach((ap) => {
      if (ap.remainingHours > 0) {
        const ed = `${ap.expire.getFullYear()}-${pad2(ap.expire.getMonth() + 1)}-${pad2(ap.expire.getDate())}`;
        const eh = pad2(ap.expire.getHours()), em = pad2(ap.expire.getMinutes());
        addEvt(`ep-${ap.patch.id}`, fmtIcsDate(ed, eh, em), fmtIcsDate(ed, eh, pad2((Number(em) + 20) % 60)), `暖程药记：核对临时芬太尼贴已满72h (${fmtMetric(ap.patch.doseMg)}mg)`, `${ap.dateKey} ${ap.patch.time} 临时追加${ap.patch.site ? '于' + ap.patch.site : ''}，已满 72 小时请确认揭除旧贴。`);
      }
    });

    // Follow-up review
    if (!appState.followUpCompleted && sch.effectiveFollowUpDue >= today) {
      addEvt(`followup-${sch.effectiveFollowUpDue}`, fmtIcsDate(sch.effectiveFollowUpDue, '08', '30'), fmtIcsDate(sch.effectiveFollowUpDue, '09', '30'), '暖程药记：两疗程后医院复查', '请带齐近两疗程血常规化验单、影像报告与复诊摘要前往医院复诊。');
    }

    const ics = [
      'BEGIN:VCALENDAR',
      'VERSION:2.0',
      'PRODID:-//WarmCareMeds//iOS PWA//ZH',
      'CALSCALE:GREGORIAN',
      'X-WR-CALNAME:暖程药记提醒',
      ...events,
      'END:VCALENDAR'
    ].join('\r\n');

    const blob = new Blob([ics], { type: 'text/calendar;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `暖程药记_iPhone日历提醒_${today}.ics`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(() => URL.revokeObjectURL(url), 2000);
    showToast('已生成 iPhone 日历提醒文件，点击「全部添加」即可准时响铃');
  }

  function buildDoctorSummaryText() {
    const today = getTodayStr();
    const sch = getCycleSchedule();
    const stats = computeStats(sch);
    const fen = getFentanylStatus(today);
    const bloodDates = Object.keys(appState.dailyRecords).filter((d) => appState.dailyRecords[d].bloodTest).sort();
    const lines = [
      '【暖程药记 · 依托泊苷 & 芬太尼复诊摘要】',
      `生成日期：${formatChineseMDW(today)}`,
      '',
      '一、依托泊苷口服双疗程（5服+16休）',
      `• 第一疗程：${formatShortMD(sch.c1Start)}～${formatShortMD(sch.c1End)}，已服 ${stats.c1}/20 粒${sch.c1DelayDays > 0 ? `（顺延+${sch.c1DelayDays}天）` : ''}`,
      `• 第二疗程：${formatShortMD(sch.c2Start)}～${formatShortMD(sch.c2End)}，已服 ${stats.c2}/20 粒${sch.c2DelayDays > 0 ? `（顺延+${sch.c2DelayDays}天）` : ''}`,
      `• 双疗程总进度：${stats.total}/40 粒（${stats.percent}%）`,
      `• 两疗程后复查：${formatChineseMDW(sch.effectiveFollowUpDue)}${appState.followUpCompleted ? `（已完成：${appState.followUpDate}）` : '（待复诊）'}`,
      '',
      '二、芬太尼透皮贴（常规 2.5mg×2片=5mg，每72h）',
      `• 当前状态：${fen.badgeText} · 常规换贴 ${stats.totalPatches} 次 · 临时追加 ${stats.totalExtraPatches} 贴`,
      fen.lastDate ? `• 最近常规贴敷：${formatChineseMDW(fen.lastDate)} ${fen.lastTime}${fen.lastSite ? `（${fen.lastSite}）` : ''}` : '• 暂无贴敷记录',
      fen.nextDate ? `• 下次常规换贴：${formatChineseMDW(fen.nextDate)}（建议轮换：${fen.recommendedSite}）` : '',
      `• 近期临时追加记录：`
    ];
    const recentExtras = [];
    Object.keys(appState.dailyRecords).sort().reverse().forEach((dk) => {
      (appState.dailyRecords[dk].extraPatches || []).forEach((p) => recentExtras.push({ dk, p }));
    });
    if (recentExtras.length) {
      recentExtras.slice(0, 6).forEach(({ dk, p }) => {
        lines.push(`  - ${dk} ${p.time} 追加 ${fmtMetric(p.doseMg)}mg${p.site ? ` · ${p.site}` : ''}${p.reason ? ` · ${p.reason}` : ''}（${p.removed ? '已揭除' : '贴敷中'}）`);
      });
    } else {
      lines.pop();
    }
    lines.push('', `三、抽血检查记录（共 ${bloodDates.length} 次）`);
    bloodDates.slice(-8).forEach((d) => {
      const r = appState.dailyRecords[d];
      const mStr = (r.labMetrics || []).map((m) => {
        if (m.notApplicable) return `${m.metricName}:不适用`;
        const refStr = m.refText || formatRefRange(m.refLow, m.refHigh);
        return `${m.metricName}:${fmtMetric(m.value)}${m.flag ? `(${m.flag})` : ''}${refStr ? `[参考${refStr}]` : ''}`;
      }).join('，');
      lines.push(`• ${d}：${mStr || r.bloodNotes || '已完成血检'}`);
    });
    return lines.filter((l, i, arr) => l !== '' || arr[i - 1] !== '').join('\n');
  }

  function openSummaryPosterDialog() {
    const today = getTodayStr();
    const sch = getCycleSchedule();
    const stats = computeStats(sch);
    const fen = getFentanylStatus(today);
    const bloodDates = Object.keys(appState.dailyRecords).filter((d) => appState.dailyRecords[d].bloodTest).sort().reverse().slice(0, 6);

    const canvas = document.createElement('canvas');
    const w = 1080;
    const h = 1420 + bloodDates.length * 72;
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext('2d');

    ctx.fillStyle = '#FBF7F2';
    ctx.fillRect(0, 0, w, h);

    const roundRect = (x, y, rw, rh, r, fill, stroke) => {
      ctx.beginPath();
      ctx.roundRect(x, y, rw, rh, r);
      if (fill) { ctx.fillStyle = fill; ctx.fill(); }
      if (stroke) { ctx.strokeStyle = stroke; ctx.lineWidth = 2.5; ctx.stroke(); }
    };

    ctx.fillStyle = '#231C17';
    ctx.font = 'bold 50px -apple-system, "PingFang SC", sans-serif';
    ctx.fillText('暖程药记 · 复诊与用药汇总', 60, 102);
    ctx.fillStyle = '#685A4F';
    ctx.font = '27px -apple-system, "PingFang SC", sans-serif';
    ctx.fillText(`依托泊苷双疗程 · 芬太尼贴 · 抽血记录  |  ${formatChineseMDW(today)}`, 60, 148);

    let y = 192;
    roundRect(56, y, w - 112, 330, 34, '#FFFDF9', '#EAE0D4');
    ctx.fillStyle = '#231C17'; ctx.font = 'bold 34px -apple-system, "PingFang SC", sans-serif';
    ctx.fillText('一、依托泊苷口服双疗程', 92, y + 64);
    ctx.fillStyle = '#C8633B';
    ctx.fillText(`${stats.total} / 40 粒 (${stats.percent}%)`, w - 375, y + 64);
    roundRect(92, y + 92, w - 184, 24, 12, '#F1E7DC');
    roundRect(92, y + 92, Math.max(24, (w - 184) * (stats.percent / 100)), 24, 12, '#C8633B');
    ctx.fillStyle = '#4B3F36'; ctx.font = '28px -apple-system, "PingFang SC", sans-serif';
    ctx.fillText(`第一疗程：${formatShortMD(sch.c1Start)}～${formatShortMD(sch.c1End)}   已服 ${stats.c1}/20 粒${sch.c1DelayDays ? ` (顺延+${sch.c1DelayDays}天)` : ''}`, 92, y + 174);
    ctx.fillText(`第二疗程：${formatShortMD(sch.c2Start)}～${formatShortMD(sch.c2End)}   已服 ${stats.c2}/20 粒${sch.c2DelayDays ? ` (顺延+${sch.c2DelayDays}天)` : ''}`, 92, y + 228);
    ctx.fillText(appState.followUpCompleted ? `两疗程后复诊：已完成 (${appState.followUpDate})` : `预计复诊日期：${formatChineseMDW(sch.effectiveFollowUpDue)} 起`, 92, y + 284);

    y += 364;
    roundRect(56, y, w - 112, 265, 34, '#FFFDF9', '#EAE0D4');
    ctx.fillStyle = '#231C17'; ctx.font = 'bold 34px -apple-system, "PingFang SC", sans-serif';
    ctx.fillText('二、芬太尼透皮贴 (2.5mg × 2片)', 92, y + 64);
    ctx.fillStyle = '#7B5D9B'; ctx.font = 'bold 32px -apple-system, "PingFang SC", sans-serif';
    ctx.fillText(fen.badgeText, 92, y + 124);
    ctx.fillStyle = '#4B3F36'; ctx.font = '28px -apple-system, "PingFang SC", sans-serif';
    const extraNote = stats.totalExtraPatches > 0 ? ` · 追加 ${stats.totalExtraPatches} 贴` : '';
    ctx.fillText(fen.lastDate ? `最近贴敷：${formatChineseMDW(fen.lastDate)} ${fen.lastTime}  常规 ${stats.totalPatches} 次${extraNote}` : `暂无贴敷记录${extraNote}`, 92, y + 180);
    ctx.fillText(fen.nextDate ? `下次换贴：${formatChineseMDW(fen.nextDate)}  建议：${fen.recommendedSite}` : '每72小时换贴，建议左右对称轮换', 92, y + 230);

    y += 298;
    const c3h = 150 + Math.max(1, bloodDates.length) * 72;
    roundRect(56, y, w - 112, c3h, 34, '#FFFDF9', '#EAE0D4');
    ctx.fillStyle = '#231C17'; ctx.font = 'bold 34px -apple-system, "PingFang SC", sans-serif';
    ctx.fillText(`三、近期抽血检查记录 (累计 ${stats.totalBlood} 次)`, 92, y + 64);
    ctx.fillStyle = '#4B3F36'; ctx.font = '27px -apple-system, "PingFang SC", sans-serif';
    let by = y + 124;
    if (!bloodDates.length) {
      ctx.fillText('暂无抽血记录，建议自然周每周检查 2 次', 92, by);
    } else {
      bloodDates.forEach((d) => {
        const r = appState.dailyRecords[d];
        const info = (r.labMetrics || []).slice(0, 4).map((m) => m.notApplicable ? `${m.metricName.split(' ')[0]}:不适用` : `${m.metricName.split(' ')[0]} ${fmtMetric(m.value)}`).join('  ') || r.bloodNotes || '已完成血检';
        ctx.fillText(`${d}   ${info.slice(0, 38)}`, 92, by);
        by += 68;
      });
    }
    ctx.fillStyle = '#8E7F72'; ctx.font = '25px -apple-system, "PingFang SC", sans-serif';
    ctx.fillText('由「暖程药记」离线生成 · 祝平安顺遂，早日康复', 60, h - 42);

    const dataUrl = canvas.toDataURL('image/png');
    openDialogSheet(`
      <div class="sheet-handle"></div>
      <div class="sec-head">
        <div>
          <h3 class="sec-title">复诊汇总长图（长按图片保存或转发微信）</h3>
          <p class="sec-sub">可发给家人或复诊时直接给主治医生查看</p>
        </div>
        <button type="button" class="glass-icon-btn round-only" data-close-dialog>✕</button>
      </div>
      <img src="${dataUrl}" alt="复诊汇总长图" style="width:100%;border-radius:20px;border:1px solid var(--glass-hairline);box-shadow:var(--glass-shadow);" />
      <div class="btn-row-2">
        <button type="button" id="btnSharePoster" class="ios-btn ios-btn-etoposide">系统分享发微信</button>
        <button type="button" class="ios-btn ios-btn-outline" data-close-dialog>完成关闭</button>
      </div>
    `);

    const btnShare = document.getElementById('btnSharePoster');
    if (btnShare) {
      btnShare.addEventListener('click', async () => {
        try {
          const res = await fetch(dataUrl);
          const blob = await res.blob();
          const file = new File([blob], `暖程药记_复诊汇总_${today}.png`, { type: 'image/png' });
          if (navigator.canShare && navigator.canShare({ files: [file] })) {
            await navigator.share({ files: [file], title: '暖程药记复诊汇总' });
            return;
          }
        } catch (_) {}
        const a = document.createElement('a');
        a.href = dataUrl;
        a.download = `暖程药记_复诊汇总_${today}.png`;
        a.click();
        showToast('已触发下载，也可直接长按上方图片存入相册');
      });
    }
  }

  // =========================================================================
  // 7. iOS Health-Grade Smooth Bézier SVG Curve Chart
  // =========================================================================
  function buildSmoothPath(pts) {
    if (pts.length === 0) return '';
    if (pts.length === 1) return `M ${pts[0].x} ${pts[0].y}`;
    let d = `M ${pts[0].x.toFixed(1)} ${pts[0].y.toFixed(1)}`;
    for (let i = 0; i < pts.length - 1; i++) {
      const p0 = pts[Math.max(0, i - 1)];
      const p1 = pts[i];
      const p2 = pts[i + 1];
      const p3 = pts[Math.min(pts.length - 1, i + 2)];
      const cp1x = p1.x + (p2.x - p0.x) / 6;
      const cp1y = p1.y + (p2.y - p0.y) / 6;
      const cp2x = p2.x - (p3.x - p1.x) / 6;
      const cp2y = p2.y - (p3.y - p1.y) / 6;
      d += ` C ${cp1x.toFixed(1)} ${cp1y.toFixed(1)}, ${cp2x.toFixed(1)} ${cp2y.toFixed(1)}, ${p2.x.toFixed(1)} ${p2.y.toFixed(1)}`;
    }
    return d;
  }

  function renderHealthCurveSvg(timeline, refLow, refHigh, unit, refLabel) {
    const valid = timeline.filter((p) => p.value !== null);
    if (!valid.length) {
      return `
        <div class="glass-subcard" style="text-align:center;padding:24px 14px;">
          <div class="muted-text">点击上方「识别化验单」或手动补录后，这里将呈现 iOS 健康风格平滑趋势曲线与安全参考带；某次未查该项目可直接标为「不适用」。</div>
        </div>
      `;
    }

    const vals = valid.map((p) => p.value);
    const lowBound = Math.min(...vals, ...(refLow !== null ? [refLow] : []));
    const highBound = Math.max(...vals, ...(refHigh !== null ? [refHigh] : []));
    const pad = Math.max((highBound - lowBound) * 0.22, highBound > 10 ? 2 : 0.5);
    const minV = Math.max(0, lowBound - pad);
    const maxV = highBound + pad;
    const span = Math.max(1, maxV - minV);

    const W = 340, H = 176, padL = 16, padR = 16, padT = 22, padB = 26;
    const plotW = W - padL - padR, plotH = H - padT - padB;
    const yOf = (v) => padT + plotH - ((v - minV) / span) * plotH;
    const xOf = (idx) => timeline.length === 1 ? padL + plotW / 2 : padL + (idx / (timeline.length - 1)) * plotW;

    const numPts = [];
    const naPts = [];
    timeline.forEach((p, idx) => {
      const x = xOf(idx);
      if (p.value !== null) {
        const y = Math.max(padT, Math.min(padT + plotH, yOf(p.value)));
        numPts.push({ ...p, x, y });
      } else if (p.isNotApplicable) {
        naPts.push({ ...p, x, y: padT + plotH - 6 });
      }
    });

    const linePath = buildSmoothPath(numPts);
    const areaPath = numPts.length >= 2
      ? `${linePath} L ${numPts[numPts.length - 1].x.toFixed(1)} ${(padT + plotH).toFixed(1)} L ${numPts[0].x.toFixed(1)} ${(padT + plotH).toFixed(1)} Z`
      : '';

    let refBandSvg = '';
    if (refLow !== null && refHigh !== null) {
      const topY = Math.max(padT, Math.min(padT + plotH, yOf(refHigh)));
      const botY = Math.max(padT, Math.min(padT + plotH, yOf(refLow)));
      refBandSvg += `<rect x="${padL}" y="${topY.toFixed(1)}" width="${plotW}" height="${Math.max(2, botY - topY).toFixed(1)}" fill="var(--sage)" opacity="0.11" rx="4" />`;
    }
    if (refLow !== null) {
      const ly = Math.max(padT, Math.min(padT + plotH, yOf(refLow)));
      refBandSvg += `<line x1="${padL}" y1="${ly.toFixed(1)}" x2="${W - padR}" y2="${ly.toFixed(1)}" stroke="var(--sage)" stroke-width="1.2" stroke-dasharray="4 4" opacity="0.65" />`;
    }
    if (refHigh !== null) {
      const hy = Math.max(padT, Math.min(padT + plotH, yOf(refHigh)));
      refBandSvg += `<line x1="${padL}" y1="${hy.toFixed(1)}" x2="${W - padR}" y2="${hy.toFixed(1)}" stroke="var(--sage)" stroke-width="1.2" stroke-dasharray="4 4" opacity="0.65" />`;
    }

    const latest = numPts[numPts.length - 1];
    const latestAbn = (refLow !== null && latest.value < refLow) || (refHigh !== null && latest.value > refHigh);

    const dotsSvg = numPts.map((pt, i) => {
      const abn = (refLow !== null && pt.value < refLow) || (refHigh !== null && pt.value > refHigh);
      const col = abn ? 'var(--rose)' : 'var(--blood)';
      return `
        <g data-chart-pt="${i}" style="cursor:pointer;">
          <circle cx="${pt.x.toFixed(1)}" cy="${pt.y.toFixed(1)}" r="12" fill="transparent" />
          <circle cx="${pt.x.toFixed(1)}" cy="${pt.y.toFixed(1)}" r="6" fill="var(--bg-base)" stroke="${col}" stroke-width="2.5" />
          <text x="${pt.x.toFixed(1)}" y="${(pt.y - 10).toFixed(1)}" text-anchor="middle" font-size="9.5" font-weight="700" fill="${col}" class="tabular">${fmtMetric(pt.value)}</text>
        </g>
      `;
    }).join('');

    const naSvg = naPts.map((pt) => `
      <g>
        <circle cx="${pt.x.toFixed(1)}" cy="${pt.y.toFixed(1)}" r="4.5" fill="var(--bg-base)" stroke="var(--ink-tertiary)" stroke-width="1.8" stroke-dasharray="2 2" />
        <text x="${pt.x.toFixed(1)}" y="${(pt.y - 8).toFixed(1)}" text-anchor="middle" font-size="8.5" font-weight="600" fill="var(--ink-tertiary)">不适用</text>
      </g>
    `).join('');

    const xLabels = timeline.map((p, idx) => {
      if (timeline.length > 5 && idx > 0 && idx < timeline.length - 1 && idx % 2 !== 0) return '';
      return `<text x="${xOf(idx).toFixed(1)}" y="${H - 6}" text-anchor="middle" font-size="9.5" fill="var(--ink-tertiary)" class="tabular">${p.shortDate}</text>`;
    }).join('');

    return `
      <div class="chart-wrap">
        <div style="display:flex;justify-content:space-between;align-items:baseline;margin-bottom:6px;">
          <div>
            <span style="font-size:11.5px;color:var(--ink-secondary);">最新测定</span>
            <span class="tabular" style="font-family:var(--font-display);font-size:21px;font-weight:700;margin-left:6px;color:${latestAbn ? 'var(--rose)' : 'var(--sage)'};">${fmtMetric(latest.value)}</span>
            <span style="font-size:12px;color:var(--ink-secondary);margin-left:2px;">${escHtml(unit)}</span>
          </div>
          <span class="muted-text tabular" style="font-size:11.5px;">${escHtml(refLabel || (refLow !== null && refHigh !== null ? `参考 ${fmtMetric(refLow)}～${fmtMetric(refHigh)}` : ''))}${naPts.length ? ` · 不适用 ${naPts.length}次` : ''}</span>
        </div>
        <svg viewBox="0 0 ${W} ${H}" style="width:100%;height:auto;display:block;overflow:visible;">
          <defs>
            <linearGradient id="warmCurveGrad" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="var(--blood)" stop-opacity="0.28" />
              <stop offset="100%" stop-color="var(--blood)" stop-opacity="0.01" />
            </linearGradient>
          </defs>
          ${refBandSvg}
          <line x1="${padL}" y1="${padT + plotH}" x2="${W - padR}" y2="${padT + plotH}" stroke="var(--glass-hairline)" stroke-width="1" />
          ${areaPath ? `<path d="${areaPath}" fill="url(#warmCurveGrad)" />` : ''}
          ${numPts.length >= 2 ? `<path d="${linePath}" fill="none" stroke="var(--blood)" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" />` : ''}
          ${naSvg}
          ${dotsSvg}
          ${xLabels}
        </svg>
      </div>
    `;
  }

  // =========================================================================
  // 8. Global UI State & Renderers
  // =========================================================================
  let appState = Store.load();
  let activeTab = 'today';
  let activeCycleTab = 1;
  let selectedMetricName = METRIC_WBC;
  let labScanState = {
    dateKey: getTodayStr(),
    dateLocked: false,
    altDate: null,
    sources: [],
    drafts: [],
    rawText: '',
    isOcrRunning: false,
    ocrIndex: 0,
    ocrTotal: 0,
    statusNote: ''
  };

  function showToast(msg) {
    const wrap = document.getElementById('toastWrap');
    const el = document.createElement('div');
    el.className = 'ios-toast';
    el.textContent = msg;
    wrap.appendChild(el);
    setTimeout(() => {
      el.style.opacity = '0';
      el.style.transform = 'translateY(-8px)';
      el.style.transition = 'all 0.25s ease';
      setTimeout(() => el.remove(), 260);
    }, 2600);
  }

  function isStandalonePwa() {
    return window.navigator.standalone === true || window.matchMedia('(display-mode: standalone)').matches;
  }

  function initTheme() {
    const saved = localStorage.getItem(STORAGE_THEME);
    const prefersDark = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
    const mode = saved || (prefersDark ? 'dark' : 'light');
    document.documentElement.setAttribute('data-theme', mode);
    updateThemeIcon(mode);
  }

  function updateThemeIcon(mode) {
    const icon = document.getElementById('iconTheme');
    if (!icon) return;
    icon.innerHTML = mode === 'dark'
      ? '<circle cx="12" cy="12" r="5"/><path d="M12 1v2M12 21v2M4.22 4.22l1.42 1.42M18.36 18.36l1.42 1.42M1 12h2M21 12h2M4.22 19.78l1.42-1.42M18.36 5.64l1.42-1.42"/>'
      : '<path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/>';
  }

  function renderApp() {
    document.querySelectorAll('.tab-item').forEach((b) => {
      b.classList.toggle('active', b.dataset.tab === activeTab);
    });
    const main = document.getElementById('mainContent');
    if (activeTab === 'today') main.innerHTML = renderTodayView();
    else if (activeTab === 'calendar') main.innerHTML = renderCalendarView();
    else if (activeTab === 'blood') main.innerHTML = renderBloodView();
    else main.innerHTML = renderBackupView();
    bindViewEvents();
  }

  // -------------------- TAB 1: TODAY --------------------
  function renderTodayView() {
    const today = getTodayStr();
    const sch = getCycleSchedule();
    const stats = computeStats(sch);
    const rec = appState.dailyRecords[today] || createEmptyDay();
    const role = getEtoposideDayRole(today, sch);
    const fen = getFentanylStatus(today);
    const weekBlood = getWeekBloodInfo(today);
    const unrecordedPast = findUnrecordedPastMedDates(today, sch);
    const showInstallBanner = !isStandalonePwa() && localStorage.getItem(STORAGE_INSTALL_DISMISSED) !== '1';

    let html = '';

    // Safari Add-to-Home-Screen Tip (only in browser, disappears once added to iPhone desktop)
    if (showInstallBanner) {
      html += `
        <div class="glass-card tint-sage" style="padding:14px 16px;">
          <div class="sec-head">
            <div class="sec-head-left">
              <div class="sec-icon" style="background:var(--sage-soft);color:var(--sage);">
                <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 16V4"/><path d="M8 8l4-4 4 4"/><path d="M4 16v2a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-2"/></svg>
              </div>
              <div>
                <div class="sec-title" style="font-size:14.5px;">添加到 iPhone 桌面，像原生 App 一样用</div>
                <div class="sec-sub">在 Safari 点底部「分享」→「添加到主屏幕」，全屏离线、永不过期</div>
              </div>
            </div>
            <button type="button" id="btnDismissInstall" class="glass-icon-btn round-only" style="width:30px;height:30px;">✕</button>
          </div>
        </div>
      `;
    }

    // 1. Hero Cycle Overview
    const heroHeadline = role.isSkippedDay
      ? `第${role.cycle === 1 ? '一' : '二'}疗程 · 今日暂缓服药`
      : role.inCycle
        ? `第${role.cycle === 1 ? '一' : '二'}疗程 · ${role.isMedDay ? `服药第 ${role.medDayIndex}/5 天` : `休息第 ${role.restDayIndex}/16 天`}`
        : role.label;

    html += `
      <section class="glass-card">
        <div class="sec-head">
          <div>
            <div class="muted-text tabular" style="font-weight:600;">${formatChineseMDW(today)}</div>
            <h2 class="sec-title" style="font-size:19px;margin-top:2px;">${heroHeadline}</h2>
          </div>
          <div style="display:flex;flex-direction:column;align-items:flex-end;gap:5px;">
            <span class="pill pill-etoposide tabular">${stats.percent}%</span>
            ${sch.totalDelayDays > 0 ? `<span class="pill pill-blood tabular">已顺延 +${sch.totalDelayDays}天</span>` : ''}
          </div>
        </div>
        <div>
          <div style="display:flex;justify-content:space-between;font-size:12px;margin-bottom:6px;">
            <span class="muted-text">依托泊苷双疗程进度</span>
            <span class="tabular" style="font-weight:700;color:var(--etoposide);">${stats.total} / 40 粒</span>
          </div>
          <div class="progress-track"><div class="progress-fill" style="width:${stats.percent}%;"></div></div>
        </div>
        <div class="stat-grid-3">
          <div class="stat-tile"><div class="stat-tile-label">第一疗程</div><div class="stat-tile-val tabular" style="color:var(--etoposide);">${stats.c1}/20粒</div></div>
          <div class="stat-tile"><div class="stat-tile-label">第二疗程</div><div class="stat-tile-val tabular" style="color:var(--fentanyl);">${stats.c2}/20粒</div></div>
          <div class="stat-tile"><div class="stat-tile-label">本周血检</div><div class="stat-tile-val tabular" style="color:${weekBlood.count >= 2 ? 'var(--sage)' : 'var(--blood)'};">${weekBlood.count}/2次</div></div>
        </div>
      </section>
    `;

    // Unrecorded past med days helper banner
    if (unrecordedPast.length > 0) {
      html += `
        <section class="glass-card tint-blood">
          <div class="sec-title" style="font-size:15px;">前 ${unrecordedPast.length} 天（${unrecordedPast.map(formatShortMD).join('、')}）未记录服依托泊苷</div>
          <div class="muted-text">如果当时因身体状况未按时服用，点击下方即可标记未服并将剩余疗程及复查日顺延至今日继续。</div>
          <button type="button" id="btnPostponePast" class="ios-btn ios-btn-blood ios-btn-sm">标记前 ${unrecordedPast.length} 天未服，顺延至今日继续</button>
        </section>
      `;
    }

    // 2. Today Etoposide Card
    if (role.isSkippedDay) {
      html += `
        <section class="glass-card tint-blood">
          <div class="sec-head">
            <div class="sec-head-left">
              <div class="sec-icon" style="background:var(--blood-soft);color:var(--blood);">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><circle cx="12" cy="12" r="9"/><line x1="10" y1="9" x2="10" y2="15"/><line x1="14" y1="9" x2="14" y2="15"/></svg>
              </div>
              <div>
                <h3 class="sec-title">今日已标记：未按时服用</h3>
                <p class="sec-sub">${escHtml(role.skipReason || '整体疗程与复查日已自动顺延')}</p>
              </div>
            </div>
            <span class="pill pill-blood">顺延中</span>
          </div>
          <div class="muted-text">今日不计入 5 个服药日；后续一旦恢复服药将自动衔接，当前预计复查日：${formatChineseMDW(sch.effectiveFollowUpDue)}。</div>
          <button type="button" id="btnResumeToday" class="ios-btn ios-btn-etoposide">今天恢复服药（改回服药日）</button>
        </section>
      `;
    } else if (role.isMedDay) {
      const capCnt = rec.capsules.filter(Boolean).length;
      const remTime = appState.etoposideReminderTime || '20:00';
      const capBtns = [0, 1, 2, 3].map((i) => {
        const on = rec.capsules[i];
        const t = rec.capsuleTimes[i] || remTime;
        return `
          <button type="button" class="dose-btn ${on ? 'active-etoposide' : ''}" data-cap-idx="${i}">
            <div>
              <div class="dose-btn-kicker">第 ${i + 1} 粒</div>
              <div class="dose-btn-main tabular">${on ? `已服 ${escHtml(t)}` : '点此打卡'}</div>
            </div>
            <span class="dose-check-dot">${on ? '✓' : (i + 1)}</span>
          </button>
        `;
      }).join('');
      html += `
        <section class="glass-card tint-etoposide">
          <div class="sec-head">
            <div class="sec-head-left">
              <div class="sec-icon" style="background:var(--etoposide-soft);color:var(--etoposide);">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="m10.5 20.5 10-10a4.95 4.95 0 1 0-7-7l-10 10a4.95 4.95 0 1 0 7 7Z"/><path d="m8.5 8.5 7 7"/></svg>
              </div>
              <div>
                <h3 class="sec-title">依托泊苷胶囊 · 共 4 粒</h3>
                <p class="sec-sub">${role.label} · 计划 ${escHtml(remTime)} 温水吞服</p>
              </div>
            </div>
            <span class="pill ${capCnt === 4 ? 'pill-sage' : 'pill-etoposide'} tabular">${capCnt}/4粒</span>
          </div>
          <div class="dose-grid-2">${capBtns}</div>
          <button type="button" id="btnAllCapsToday" class="ios-btn ${capCnt === 4 ? 'ios-btn-sage' : 'ios-btn-etoposide'}">
            ${capCnt === 4 ? '✓ 今日 4 粒已全部完成（再点撤销）' : '一键打卡今晚 4 粒依托泊苷'}
          </button>
          ${capCnt === 0 ? `<button type="button" id="btnSkipToday" class="ios-btn ios-btn-outline blood-outline ios-btn-sm">今日未按时服用（暂停 · 整体疗程后延）</button>` : ''}
        </section>
      `;
    } else {
      const restDesc = role.cycle === 1
        ? `第一疗程休息期（第 ${role.restDayIndex}/16 天），距第二疗程（${formatShortMD(sch.c2Start)}）还有 ${Math.max(0, diffDays(today, sch.c2Start))} 天。`
        : role.cycle === 2
          ? `第二疗程休息期（第 ${role.restDayIndex}/16 天），距两疗程后复查（${formatShortMD(sch.effectiveFollowUpDue)}）还有 ${Math.max(0, diffDays(today, sch.effectiveFollowUpDue))} 天。`
          : '今日非依托泊苷服药日，请安心休养并关注芬太尼换贴与自然周血检。';
      html += `
        <section class="glass-card tint-sage">
          <div class="sec-head">
            <div class="sec-head-left">
              <div class="sec-icon" style="background:var(--sage-soft);color:var(--sage);">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22c5.523 0 10-4.477 10-10S17.523 2 12 2 2 6.477 2 12s4.477 10 10 10z"/><path d="M8 14s1.5 2 4 2 4-2 4-2"/><line x1="9" y1="9" x2="9.01" y2="9"/><line x1="15" y1="9" x2="15.01" y2="9"/></svg>
              </div>
              <div>
                <h3 class="sec-title">今日为依托泊苷休息期</h3>
                <p class="sec-sub">${role.label}</p>
              </div>
            </div>
          </div>
          <div class="muted-text">${restDesc}</div>
          <button type="button" class="ios-btn ios-btn-outline ios-btn-sm" data-open-day="${today}">记录今日体感 / 补录详情</button>
        </section>
      `;
    }

    // 3. Today Fentanyl Patch Card
    const fenPillClass = fen.stage === 'applied_today' ? 'pill-sage' : (fen.stage === 'due_today' || fen.stage === 'overdue') ? 'pill-rose' : 'pill-fentanyl';
    const fenDetail = fen.stage === 'applied_today'
      ? `下次换贴：${formatChineseMDW(fen.nextDate)} ${fen.lastTime}${fen.lastSite ? ` · 当前部位：${fen.lastSite}` : ''}`
      : fen.stage === 'wearing'
        ? `上次贴敷：${formatChineseMDW(fen.lastDate)} ${fen.lastTime}${fen.lastSite ? `（${fen.lastSite}）` : ''} · 下次换贴：${formatChineseMDW(fen.nextDate)}${fen.remainingHours > 0 ? `（约剩 ${Math.floor(fen.remainingHours / 24) > 0 ? Math.floor(fen.remainingHours / 24) + '天' : ''}${fen.remainingHours % 24}小时）` : ''}`
        : fen.stage === 'due_today'
          ? `上次贴敷（${formatShortMD(fen.lastDate)} ${fen.lastTime}）已满 72 小时，请揭除旧贴清洁皮肤后更换 2 片新贴。`
          : fen.stage === 'overdue'
            ? `距上次贴敷（${formatShortMD(fen.lastDate)}）已超过 3 天，请尽快检查并更换 2 片新贴。`
            : '记录贴敷后自动启动 72 小时精确倒计时，并推荐皮肤轮换部位。';

    const patchBtns = [0, 1].map((i) => {
      const on = rec.patches[i];
      const t = rec.patchTimes[i] || '已贴';
      return `
        <button type="button" class="dose-btn ${on ? 'active-fentanyl' : ''}" data-patch-idx="${i}">
          <div>
            <div class="dose-btn-kicker">第 ${i + 1} 片 · 2.5mg</div>
            <div class="dose-btn-main tabular">${on ? `已贴 ${escHtml(t)}` : '点此打卡'}</div>
          </div>
          <span class="dose-check-dot">${on ? '✓' : (i + 1)}</span>
        </button>
      `;
    }).join('');

    const siteOptions = ['<option value="">选择贴敷部位...</option>', ...PATCH_SITES.map((s) => `<option value="${escHtml(s)}" ${rec.patchSite === s ? 'selected' : ''}>${escHtml(s)}</option>`)].join('');
    const activeExtras = getActiveExtraPatches(today);
    const todayExtras = rec.extraPatches || [];
    const todayTotalDoseMg = rec.patches.filter(Boolean).length * 2.5 + todayExtras.reduce((s, p) => s + (p.doseMg || 0), 0);

    const activeExtrasHtml = (todayExtras.length || activeExtras.length) ? `
      <div class="glass-subcard" style="display:flex;flex-direction:column;gap:8px;border:1px solid var(--rose);background:var(--rose-soft);">
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <strong style="font-size:12.5px;color:var(--rose);">临时追加芬太尼（贴敷中 ${activeExtras.length} 贴）</strong>
          ${todayExtras.length ? `<span class="muted-text tabular" style="font-size:11.5px;">今日总贴 ${fmtMetric(todayTotalDoseMg)}mg</span>` : ''}
        </div>
        ${activeExtras.length ? activeExtras.map((ap) => {
          const remTxt = ap.remainingHours > 0
            ? `约剩 ${Math.floor(ap.remainingHours / 24) > 0 ? Math.floor(ap.remainingHours / 24) + '天' : ''}${ap.remainingHours % 24}小时满72h`
            : '已满72h · 请确认揭除';
          const meta = [ap.patch.site, ap.patch.reason, remTxt].filter(Boolean).join(' · ');
          return `
            <div class="list-row" style="padding:8px 10px;gap:8px;">
              <div style="min-width:0;flex:1;">
                <div class="tabular" style="font-size:12.5px;font-weight:700;">${formatShortMD(ap.dateKey)} ${escHtml(ap.patch.time)} · 追加 ${fmtMetric(ap.patch.doseMg)}mg</div>
                <div class="muted-text" style="font-size:11px;color:${ap.remainingHours <= 0 ? 'var(--rose)' : 'var(--ink-secondary)'};">${escHtml(meta)}</div>
              </div>
              <button type="button" class="pill pill-sage" style="border:none;cursor:pointer;" data-toggle-ep-rm="${escHtml(ap.dateKey)}|${escHtml(ap.patch.id)}">已揭除</button>
              <button type="button" style="border:none;background:none;color:var(--ink-tertiary);font-size:14px;cursor:pointer;" data-del-ep="${escHtml(ap.dateKey)}|${escHtml(ap.patch.id)}">✕</button>
            </div>
          `;
        }).join('') : `<div class="muted-text" style="font-size:11.5px;">今日追加的临时贴已全部标记揭除</div>`}
      </div>
    ` : '';

    html += `
      <section class="glass-card ${fen.stage === 'due_today' || fen.stage === 'overdue' ? 'tint-rose' : 'tint-fentanyl'}">
        <div class="sec-head">
          <div class="sec-head-left">
            <div class="sec-icon" style="background:var(--fentanyl-soft);color:var(--fentanyl);">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><rect x="4" y="4" width="16" height="16" rx="4"/><path d="M9 12h6M12 9v6"/></svg>
            </div>
            <div>
              <h3 class="sec-title">芬太尼透皮贴 · 2.5mg×2片</h3>
              <p class="sec-sub">总量 5mg · 每满 72 小时更换</p>
            </div>
          </div>
          <span class="pill ${fenPillClass} tabular">${escHtml(fen.badgeText)}</span>
        </div>
        <div class="muted-text">${escHtml(fenDetail)}</div>
        ${fen.stage !== 'applied_today' ? `<div class="glass-subcard" style="padding:9px 12px;font-size:12.5px;color:var(--fentanyl);font-weight:600;">建议本次轮换部位：${escHtml(fen.recommendedSite)}</div>` : ''}
        <div class="dose-grid-2">${patchBtns}</div>
        <div class="btn-row-2">
          <select id="todaySiteSelect" class="ios-select" style="font-size:13px;">${siteOptions}</select>
          <button type="button" id="btnAllPatchesToday" class="ios-btn ios-btn-fentanyl" style="min-height:44px;font-size:13.5px;">${rec.patches.every(Boolean) ? '✓ 已贴 2/2 片' : '一键贴好 2 片'}</button>
        </div>
        ${activeExtrasHtml}
        <button type="button" id="btnAddExtraPatchToday" class="ios-btn ios-btn-outline ios-btn-sm" style="color:var(--fentanyl);border-color:rgba(123,93,155,0.42);">+ 疼痛加剧 · 临时追加一贴芬太尼</button>
      </section>
    `;

    // 4. Quick Blood & Follow-up Row
    const daysToFollow = diffDays(today, sch.effectiveFollowUpDue);
    html += `
      <div class="btn-row-2" style="gap:10px;">
        <section class="glass-card tint-blood" style="padding:14px;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <span class="sec-title" style="font-size:15px;">抽血检查</span>
            <span class="pill ${weekBlood.count >= 2 ? 'pill-sage' : 'pill-blood'} tabular">${weekBlood.count}/2</span>
          </div>
          <div class="muted-text tabular" style="font-size:11.5px;">本周 ${formatShortMD(weekBlood.monday)}～${formatShortMD(weekBlood.sunday)}</div>
          <button type="button" id="btnTodayScanLab" class="ios-btn ios-btn-blood ios-btn-sm">解析化验单</button>
          <button type="button" id="btnToggleBloodToday" class="ios-btn ios-btn-outline ios-btn-sm">${rec.bloodTest ? '今日已血检 ✓' : '快速打卡血检'}</button>
        </section>

        <section class="glass-card ${appState.followUpCompleted ? 'tint-sage' : 'tint-rose'}" style="padding:14px;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <span class="sec-title" style="font-size:15px;">两疗程复查</span>
            <span class="pill ${appState.followUpCompleted ? 'pill-sage' : 'pill-rose'} tabular">${appState.followUpCompleted ? '已复诊' : daysToFollow > 0 ? `剩${daysToFollow}天` : '复诊期'}</span>
          </div>
          <div class="muted-text tabular" style="font-size:11.5px;">${formatChineseMDW(sch.effectiveFollowUpDue)}</div>
          <button type="button" id="btnToggleFollowToday" class="ios-btn ${appState.followUpCompleted ? 'ios-btn-sage' : 'ios-btn-rose'} ios-btn-sm">${appState.followUpCompleted ? '已完成复诊' : '登记复诊完成'}</button>
          <button type="button" id="btnExportIcsQuick" class="ios-btn ios-btn-outline ios-btn-sm">导入iPhone日历</button>
        </section>
      </div>
    `;

    return html;
  }

  // -------------------- TAB 2: CALENDAR --------------------
  function renderCalendarView() {
    const today = getTodayStr();
    const sch = getCycleSchedule();
    const cStart = activeCycleTab === 1 ? sch.c1Start : sch.c2Start;
    const cEnd = activeCycleTab === 1 ? sch.c1End : sch.c2End;

    const firstMon = getNaturalWeekMonday(cStart);
    const lastMon = getNaturalWeekMonday(cEnd);
    const weeks = [];
    let cur = firstMon;
    while (cur <= lastMon) { weeks.push(cur); cur = addDays(cur, 7); }

    let weeksHtml = weeks.map((mon, wIdx) => {
      const sun = addDays(mon, 6);
      const wb = getWeekBloodInfo(mon);
      const cells = [0, 1, 2, 3, 4, 5, 6].map((i) => {
        const d = addDays(mon, i);
        const rec = appState.dailyRecords[d];
        const role = getEtoposideDayRole(d, sch);
        const fen = getFentanylStatus(d);
        const capCnt = rec && rec.capsules ? rec.capsules.filter(Boolean).length : 0;
        const inCycle = role.cycle === activeCycleTab;
        const cls = [
          'cal-day-cell',
          !inCycle ? 'out-cycle' : '',
          role.isSkippedDay ? 'skipped-day' : (role.isMedDay ? (capCnt === 4 ? 'med-done' : 'med-day') : ''),
          d === today ? 'is-today' : ''
        ].filter(Boolean).join(' ');

        const medTag = role.isSkippedDay
          ? `<div class="cal-tag" style="background:var(--blood-soft);color:var(--blood);">暂缓</div>`
          : role.inCycle && role.isMedDay
            ? `<div class="cal-tag tabular" style="background:${capCnt === 4 ? 'var(--sage-soft)' : 'var(--etoposide-soft)'};color:${capCnt === 4 ? 'var(--sage)' : 'var(--etoposide)'};">药${capCnt}/4</div>`
            : role.inCycle
              ? `<div class="cal-tag tabular" style="background:var(--glass-bg);color:var(--ink-tertiary);">休D${role.restDayIndex}</div>`
              : '';

        const fenUrg = fen.stage === 'due_today' || fen.stage === 'overdue';
        const extraCnt = rec && Array.isArray(rec.extraPatches) ? rec.extraPatches.length : 0;
        const fenLabel = fen.shortText
          ? (extraCnt > 0 ? `${fen.shortText}+${extraCnt}` : fen.shortText)
          : (extraCnt > 0 ? `+${extraCnt}贴` : '');
        const fenTag = fenLabel
          ? `<div class="cal-tag" style="background:${(fenUrg || extraCnt > 0) ? 'var(--rose-soft)' : 'var(--fentanyl-soft)'};color:${(fenUrg || extraCnt > 0) ? 'var(--rose)' : 'var(--fentanyl)'};">${fenLabel}</div>`
          : '';
        const bloodTag = rec && rec.bloodTest
          ? `<div class="cal-tag" style="background:var(--blood-soft);color:var(--blood);">血检</div>`
          : '';

        return `
          <button type="button" class="${cls}" data-open-day="${d}">
            <span class="cal-day-num tabular">${d === today ? '今' : formatShortMD(d)}</span>
            <div class="cal-tags">${medTag}${fenTag}${bloodTag}</div>
          </button>
        `;
      }).join('');

      return `
        <section class="glass-card" style="padding:14px;">
          <div class="sec-head">
            <div>
              <div class="sec-title" style="font-size:14.5px;">自然周 ${wIdx + 1}</div>
              <div class="sec-sub tabular">周一 ${formatShortMD(mon)} ～ 周日 ${formatShortMD(sun)}</div>
            </div>
            <span class="pill ${wb.count >= 2 ? 'pill-sage' : 'pill-blood'} tabular">血检 ${wb.count}/2</span>
          </div>
          <div class="week-days-head"><span>一</span><span>二</span><span>三</span><span>四</span><span>五</span><span>六</span><span>日</span></div>
          <div class="week-days-grid">${cells}</div>
        </section>
      `;
    }).join('');

    return `
      <section class="glass-card">
        <div class="sec-head">
          <div>
            <h2 class="sec-title">自然周全景疗程表</h2>
            <p class="sec-sub">${sch.totalDelayDays > 0 ? `因暂停/未按时服用，整体疗程已顺延 +${sch.totalDelayDays} 天` : '轻点任意一天可补录双药、暂停顺延与血检'}</p>
          </div>
        </div>
        <div class="btn-row-2">
          <div>
            <div class="muted-text" style="font-size:11px;margin-bottom:4px;">第一疗程第1天</div>
            <input type="date" id="inputC1Start" class="ios-input tabular" value="${sch.c1Start}" />
          </div>
          <div>
            <div class="muted-text" style="font-size:11px;margin-bottom:4px;">第二疗程第1天</div>
            <input type="date" id="inputC2Start" class="ios-input tabular" value="${sch.c2Start}" />
          </div>
        </div>
        <button type="button" id="btnShiftC1Today" class="ios-btn ios-btn-outline ios-btn-sm">一键顺延第一疗程至今日第 1 天</button>
        <div class="ios-segmented">
          <button type="button" class="ios-seg-btn ${activeCycleTab === 1 ? 'active' : ''}" data-cycle-tab="1">第一疗程 (${formatShortMD(sch.c1Start)}～${formatShortMD(sch.c1End)})</button>
          <button type="button" class="ios-seg-btn ${activeCycleTab === 2 ? 'active' : ''}" data-cycle-tab="2">第二疗程 (${formatShortMD(sch.c2Start)}～${formatShortMD(sch.c2End)})</button>
        </div>
      </section>
      ${weeksHtml}
    `;
  }

  // -------------------- TAB 3: BLOOD & FOLLOW-UP --------------------
  function renderBloodView() {
    const today = getTodayStr();
    const sch = getCycleSchedule();
    const weekBlood = getWeekBloodInfo(today);
    const allNames = getAllMetricNames();
    if (!allNames.includes(selectedMetricName)) selectedMetricName = allNames[0] || METRIC_WBC;

    const bloodDatesAsc = Object.keys(appState.dailyRecords)
      .filter((d) => appState.dailyRecords[d].bloodTest || (appState.dailyRecords[d].labMetrics || []).length > 0)
      .sort();

    const spec = KNOWN_SPECS.find((s) => s.name === selectedMetricName);
    const timeline = bloodDatesAsc.map((dk) => {
      const r = appState.dailyRecords[dk];
      const m = (r.labMetrics || []).find((x) => x.metricName === selectedMetricName);
      const spLo = spec ? spec.lo : null;
      const spHi = spec ? spec.hi : null;
      if (m && m.notApplicable) {
        const lo = m.refLow ?? spLo, hi = m.refHigh ?? spHi;
        const rText = m.refText || formatRefRange(lo, hi);
        return { dateKey: dk, shortDate: dk.slice(5), value: null, isNotApplicable: true, unit: m.unit || (spec ? spec.unit : ''), refLow: lo, refHigh: hi, refText: rText, refFromReport: Boolean(m.refFromReport) };
      }
      if (m && m.value !== null) {
        const lo = m.refLow ?? spLo, hi = m.refHigh ?? spHi;
        const rText = m.refText || formatRefRange(lo, hi);
        return { dateKey: dk, shortDate: dk.slice(5), value: m.value, isNotApplicable: false, unit: m.unit || (spec ? spec.unit : ''), refLow: lo, refHigh: hi, refText: rText, refFromReport: Boolean(m.refFromReport) };
      }
      return { dateKey: dk, shortDate: dk.slice(5), value: null, isNotApplicable: false, unit: spec ? spec.unit : '', refLow: spLo, refHigh: spHi, refText: formatRefRange(spLo, spHi), refFromReport: false };
    });

    const latestRefPt = [...timeline].reverse().find((t) => t.refFromReport) ||
      [...timeline].reverse().find((t) => t.refText || t.refLow !== null || t.refHigh !== null) || null;
    const refLow = latestRefPt && latestRefPt.refLow !== null ? latestRefPt.refLow : (spec ? spec.lo : null);
    const refHigh = latestRefPt && latestRefPt.refHigh !== null ? latestRefPt.refHigh : (spec ? spec.hi : null);
    const refDisplay = (latestRefPt && latestRefPt.refText) || formatRefRange(refLow, refHigh);
    const refLabel = refDisplay ? `${latestRefPt && latestRefPt.refFromReport ? '本院参考' : '默认参考'} ${refDisplay}` : '';
    const unit = ([...timeline].reverse().find((t) => t.unit) || {}).unit || (spec ? spec.unit : '');

    // Low CBC gentle alerts from latest blood test
    const latestBloodDate = bloodDatesAsc[bloodDatesAsc.length - 1];
    const alerts = [];
    if (latestBloodDate) {
      const lr = appState.dailyRecords[latestBloodDate];
      const findV = (name) => {
        const m = (lr.labMetrics || []).find((x) => x.metricName === name && !x.notApplicable && x.value !== null);
        return m ? m.value : null;
      };
      const wbc = findV(METRIC_WBC) ?? lr.wbc;
      const anc = findV(METRIC_ANC) ?? lr.anc;
      const plt = findV(METRIC_PLT) ?? lr.plt;
      if (wbc !== null && wbc < 3.0) alerts.push({ name: METRIC_WBC, val: `${fmtMetric(wbc)} ×10⁹/L`, tip: '白细胞偏低，建议联系主治医生确认是否需升白治疗，注意防感染。' });
      if (anc !== null && anc < 1.5) alerts.push({ name: METRIC_ANC, val: `${fmtMetric(anc)} ×10⁹/L`, tip: '中性粒细胞偏低，如伴发热请立即就医并联系主治医生。' });
      if (plt !== null && plt < 100) alerts.push({ name: METRIC_PLT, val: `${fmtMetric(plt)} ×10⁹/L`, tip: '血小板偏低，请避免磕碰硬食并及时复查。' });
    }

    const chipsHtml = allNames.map((n) => `<button type="button" class="chip-btn ${n === selectedMetricName ? 'active' : ''}" data-metric-chip="${escHtml(n)}">${escHtml(n)}</button>`).join('');

    const timelineRows = timeline.slice().reverse().slice(0, 6).map((pt) => {
      let rightHtml = '';
      if (pt.value !== null) {
        const abn = (pt.refLow !== null && pt.value < pt.refLow) || (pt.refHigh !== null && pt.value > pt.refHigh);
        rightHtml = `<span class="tabular" style="font-weight:700;color:${abn ? 'var(--rose)' : 'var(--sage)'};">${fmtMetric(pt.value)} ${escHtml(pt.unit)}</span>`;
      } else if (pt.isNotApplicable) {
        rightHtml = `<button type="button" class="pill pill-neutral" style="border:none;cursor:pointer;" data-toggle-na-date="${pt.dateKey}">不适用（点此取消）</button>`;
      } else {
        rightHtml = `
          <div style="display:flex;gap:6px;">
            <button type="button" class="pill pill-blood" style="border:none;cursor:pointer;" data-toggle-na-date="${pt.dateKey}">标为不适用</button>
            <button type="button" class="pill pill-neutral" style="border:none;cursor:pointer;" data-open-day="${pt.dateKey}">补填</button>
          </div>
        `;
      }
      return `<div class="list-row"><div style="display:flex;flex-direction:column;gap:2px;"><span class="tabular" style="font-weight:600;">${pt.dateKey}</span>${pt.refText ? `<span class="muted-text tabular" style="font-size:11px;">${pt.refFromReport ? '本院参考' : '默认参考'} ${escHtml(pt.refText)}</span>` : ''}</div>${rightHtml}</div>`;
    }).join('');

    const checkedSet = new Set((appState.followUpChecklistCsv || '').split('|').filter(Boolean));
    const checklistHtml = CHECKLIST_ITEMS.map((item) => {
      const done = checkedSet.has(item);
      return `
        <button type="button" class="list-row" style="width:100%;text-align:left;cursor:pointer;font-family:inherit;background:${done ? 'var(--sage-soft)' : 'var(--glass-sub)'};" data-checklist="${escHtml(item)}">
          <span style="font-size:13.5px;color:${done ? 'var(--sage)' : 'var(--ink-primary)'};font-weight:${done ? 600 : 500};">${done ? '✓ ' : '○ '}${escHtml(item)}</span>
        </button>
      `;
    }).join('');

    const daysLeft = diffDays(today, sch.effectiveFollowUpDue);

    return `
      <section class="glass-card tint-blood">
        <div class="sec-head">
          <div class="sec-head-left">
            <div class="sec-icon" style="background:var(--blood-soft);color:var(--blood);">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1"><path d="M4 7V5a2 2 0 0 1 2-2h2M16 3h2a2 2 0 0 1 2 2v2M20 17v2a2 2 0 0 1-2 2h-2M8 21H6a2 2 0 0 1-2-2v-2M7 12h10"/></svg>
            </div>
            <div>
              <h2 class="sec-title">医院抽血化验单快速录入</h2>
              <p class="sec-sub">支持 iPhone 实况文本一键秒解析 & 选报告照片离线识图</p>
            </div>
          </div>
        </div>
        <div class="btn-row-2">
          <button type="button" id="btnOpenLabSheet" class="ios-btn ios-btn-blood">识别 / 解析化验单</button>
          <button type="button" class="ios-btn ios-btn-outline" data-open-day="${today}">手动补录今日</button>
        </div>
      </section>

      ${alerts.length ? `
        <section class="glass-card tint-rose">
          <h3 class="sec-title" style="color:var(--rose);">血常规指标温和提示 (${latestBloodDate})</h3>
          ${alerts.map((a) => `
            <div class="glass-subcard">
              <div style="display:flex;justify-content:space-between;font-weight:700;color:var(--rose);margin-bottom:4px;"><span>${a.name}</span><span class="tabular">${a.val}</span></div>
              <div class="muted-text" style="color:var(--ink-primary);">${a.tip}</div>
            </div>
          `).join('')}
        </section>
      ` : ''}

      <section class="glass-card">
        <div class="sec-head">
          <div>
            <h3 class="sec-title">全项目抽血指标曲线</h3>
            <p class="sec-sub">本周血检 ${weekBlood.count}/2 次 · 共追踪 ${allNames.length} 项指标</p>
          </div>
        </div>
        <div class="chips-scroll">${chipsHtml}</div>
        ${renderHealthCurveSvg(timeline, refLow, refHigh, unit, refLabel)}
        ${timelineRows ? `<div style="display:flex;flex-direction:column;gap:6px;"><div class="muted-text" style="font-size:11.5px;">「${escHtml(selectedMetricName)}」历次记录（未查项可一键标为不适用）</div>${timelineRows}</div>` : ''}
      </section>

      <section class="glass-card ${appState.followUpCompleted ? 'tint-sage' : 'tint-rose'}">
        <div class="sec-head">
          <div>
            <h3 class="sec-title">两疗程后医院复查中心</h3>
            <p class="sec-sub">${sch.totalDelayDays > 0 ? `已随疗程顺延 +${sch.totalDelayDays} 天重算` : '第2周期（服5天+休16天）结束后复查'}</p>
          </div>
          <span class="pill ${appState.followUpCompleted ? 'pill-sage' : 'pill-rose'} tabular">${appState.followUpCompleted ? '已完成' : daysLeft > 0 ? `还有${daysLeft}天` : '复查期'}</span>
        </div>
        <div class="list-row">
          <div>
            <div class="muted-text" style="font-size:11px;">${sch.isFollowUpCustom ? '自定义医院预约日' : '自动推算复查日'}</div>
            <div class="tabular" style="font-weight:700;">${formatChineseMDW(sch.effectiveFollowUpDue)}</div>
          </div>
          <input type="date" id="inputFollowUpCustom" class="ios-input tabular" style="width:155px;min-height:38px;font-size:13.5px;" value="${sch.effectiveFollowUpDue}" />
        </div>
        <div style="display:flex;flex-direction:column;gap:6px;">${checklistHtml}</div>
        <button type="button" id="btnToggleFollowCard" class="ios-btn ${appState.followUpCompleted ? 'ios-btn-sage' : 'ios-btn-rose'}">
          ${appState.followUpCompleted ? `✓ 已完成复诊（${appState.followUpDate}，点此撤销）` : '登记已完成医院复诊'}
        </button>
      </section>

      <section class="glass-card">
        <h3 class="sec-title">复诊汇总与 iPhone 日历提醒</h3>
        <div class="btn-row-2">
          <button type="button" id="btnGenPoster" class="ios-btn ios-btn-etoposide ios-btn-sm">生成复诊汇总长图</button>
          <button type="button" id="btnCopySummary" class="ios-btn ios-btn-outline ios-btn-sm">复制微信摘要文本</button>
        </div>
        <button type="button" id="btnExportIcsBlood" class="ios-btn ios-btn-sage ios-btn-sm">一键导入 iPhone 日历闹钟 (.ics)</button>
      </section>
    `;
  }

  // -------------------- TAB 4: BACKUP & SYNC --------------------
  function renderBackupView() {
    const snaps = Store.getSnapshots();
    const snapsHtml = snaps.length
      ? snaps.slice(0, 8).map((s) => {
          const d = new Date(s.ts);
          const tStr = `${d.getMonth() + 1}/${d.getDate()} ${pad2(d.getHours())}:${pad2(d.getMinutes())}`;
          return `
            <div class="list-row">
              <div style="min-width:0;flex:1;">
                <div style="font-size:13.5px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escHtml(s.reason)}</div>
                <div class="muted-text tabular" style="font-size:11.5px;">${tStr}</div>
              </div>
              <button type="button" class="pill pill-fentanyl" style="border:none;cursor:pointer;" data-restore-snap="${s.id}">回退</button>
            </div>
          `;
        }).join('')
      : '<div class="muted-text" style="text-align:center;padding:12px;">暂无历史快照</div>';

    return `
      <section class="glass-card tint-etoposide">
        <h2 class="sec-title">与安卓手机 / 家人 100% 互通同步</h2>
        <p class="sec-sub">在微信收到安卓端发来的备份消息或 .json 文件，点下方一键导入（支持智能合并，绝不丢记录）</p>
        <div class="btn-row-2">
          <button type="button" id="btnImportClipboard" class="ios-btn ios-btn-etoposide">剪贴板秒导入</button>
          <label class="ios-btn ios-btn-fentanyl" style="cursor:pointer;">
            选 .json 文件
            <input type="file" id="inputImportFile" accept=".json,application/json,text/plain" class="hidden" />
          </label>
        </div>
        <textarea id="pasteImportBox" class="ios-textarea" placeholder="或长按此处粘贴微信里的备份文本（含中文前后说明也能自动识别）..."></textarea>
        <button type="button" id="btnParsePasteBox" class="ios-btn ios-btn-sage ios-btn-sm">识别上方粘贴的备份文本</button>
      </section>

      <section class="glass-card">
        <h3 class="sec-title">导出备份发给家人（微信 / iCloud）</h3>
        <div class="btn-row-2">
          <button type="button" id="btnShareJsonBackup" class="ios-btn ios-btn-sage ios-btn-sm">发微信 .json 文件</button>
          <button type="button" id="btnCopyJsonBackup" class="ios-btn ios-btn-outline ios-btn-sm">复制备份文本</button>
        </div>
        <button type="button" id="btnExportIcsBackup" class="ios-btn ios-btn-blood ios-btn-sm">一键把服药/换贴/复查导入 iPhone 日历闹钟</button>
      </section>

      <section class="glass-card">
        <div class="sec-head">
          <div>
            <h3 class="sec-title">服药时间与本地时光机</h3>
            <p class="sec-sub">双区校验自愈存储 · 每次操作自动留存快照</p>
          </div>
          <span class="pill pill-fentanyl tabular">${snaps.length} 份</span>
        </div>
        <div class="list-row">
          <span style="font-size:13.5px;font-weight:600;">依托泊苷每晚提醒时间</span>
          <input type="time" id="inputReminderTime" class="ios-input tabular" style="width:118px;min-height:36px;" value="${escHtml(appState.etoposideReminderTime || '20:00')}" />
        </div>
        <div style="display:flex;flex-direction:column;gap:7px;">${snapsHtml}</div>
      </section>
    `;
  }

  // =========================================================================
  // 9. Bottom Sheets (Day Editor, Lab Report Scanner, Skip / Import Dialog)
  // =========================================================================
  function openSheet(backdropId) {
    document.getElementById(backdropId).classList.add('open');
  }
  function closeSheet(backdropId) {
    document.getElementById(backdropId).classList.remove('open');
  }
  function openDialogSheet(innerHtml) {
    const body = document.getElementById('dialogSheetBody');
    body.innerHTML = innerHtml;
    openSheet('dialogSheetBackdrop');
    body.querySelectorAll('[data-close-dialog]').forEach((b) => b.addEventListener('click', () => closeSheet('dialogSheetBackdrop')));
  }

  function openSkipReasonDialog(dateKey) {
    let chosen = SKIP_REASONS[0];
    openDialogSheet(`
      <div class="sheet-handle"></div>
      <div class="sec-head">
        <div>
          <h3 class="sec-title">记录未按时服用依托泊苷</h3>
          <p class="sec-sub">标记后不计入 5 个服药日，后续疗程与复查日自动顺延 +1 天</p>
        </div>
        <button type="button" class="glass-icon-btn round-only" data-close-dialog>✕</button>
      </div>
      <div id="skipReasonChips" class="wrap-tags">
        ${SKIP_REASONS.map((r, i) => `<button type="button" class="chip-btn ${i === 0 ? 'active' : ''}" data-skip-r="${escHtml(r)}">${escHtml(r)}</button>`).join('')}
      </div>
      <input type="text" id="inputSkipCustom" class="ios-input" placeholder="补充原因备注（选填）" />
      <button type="button" id="btnConfirmSkip" class="ios-btn ios-btn-blood">确认暂缓并自动顺延疗程</button>
    `);
    document.querySelectorAll('[data-skip-r]').forEach((btn) => {
      btn.addEventListener('click', () => {
        chosen = btn.dataset.skipR;
        document.querySelectorAll('[data-skip-r]').forEach((b) => b.classList.toggle('active', b === btn));
      });
    });
    document.getElementById('btnConfirmSkip').addEventListener('click', () => {
      const extra = document.getElementById('inputSkipCustom').value.trim();
      const rec = appState.dailyRecords[dateKey] ? { ...appState.dailyRecords[dateKey] } : createEmptyDay();
      rec.capsules = [false, false, false, false];
      rec.capsuleTimes = ['', '', '', ''];
      rec.etoposideSkipped = true;
      rec.etoposideSkipReason = [chosen, extra].filter(Boolean).join(' · ');
      appState.dailyRecords[dateKey] = rec;
      Store.save(`标记 ${dateKey} 未按时服用（疗程顺延）`);
      closeSheet('dialogSheetBackdrop');
      showToast('已标记今日未服，整体疗程及复查日已自动顺延 +1 天');
      renderApp();
    });
  }

  function openAddExtraPatchDialog(dateKey, recommendedSite, onConfirm) {
    let selectedDose = 2.5;
    let selectedReason = EXTRA_PATCH_REASONS[0];
    const defaultSite = (recommendedSite || '').split(' + ')[0] || '';
    let selectedSite = defaultSite;
    let timeVal = getNowHM();
    let noteVal = '';

    const renderExtraBody = () => {
      openDialogSheet(`
        <div class="sheet-handle"></div>
        <div class="sec-head">
          <div>
            <h3 class="sec-title">临时追加芬太尼贴</h3>
            <p class="sec-sub">${dateKey} · 独立计时 72 小时，不影响常规 2 片换贴周期</p>
          </div>
          <button type="button" class="glass-icon-btn round-only" data-close-dialog>✕</button>
        </div>
        <div class="list-row">
          <span style="font-size:13.5px;font-weight:600;">贴敷时间</span>
          <input type="time" id="epInputTime" class="ios-input tabular" style="width:126px;min-height:38px;" value="${escHtml(timeVal)}" />
        </div>
        <div style="display:flex;flex-direction:column;gap:6px;">
          <strong style="font-size:13px;">追加剂量（单片规格）</strong>
          <div style="display:flex;gap:8px;">
            ${EXTRA_PATCH_DOSES_MG.map((d) => `<button type="button" class="chip-btn ${selectedDose === d ? 'active' : ''}" style="flex:1;justify-content:center;${selectedDose === d ? 'background:var(--fentanyl);' : ''}" data-ep-dose="${d}">${fmtMetric(d)}mg</button>`).join('')}
          </div>
        </div>
        <div style="display:flex;flex-direction:column;gap:6px;">
          <strong style="font-size:13px;">贴敷部位（请避开旧贴处）</strong>
          <select id="epSelectSite" class="ios-select" style="font-size:13.5px;">
            <option value="">选择部位（选填）</option>
            ${SINGLE_PATCH_SITES.map((s) => `<option value="${escHtml(s)}" ${selectedSite === s ? 'selected' : ''}>${escHtml(s)}</option>`).join('')}
          </select>
        </div>
        <div style="display:flex;flex-direction:column;gap:6px;">
          <strong style="font-size:13px;">追加原因</strong>
          <div class="wrap-tags">
            ${EXTRA_PATCH_REASONS.map((r) => `<button type="button" class="chip-btn ${selectedReason === r ? 'active' : ''}" style="${selectedReason === r ? 'background:var(--fentanyl);' : ''}" data-ep-reason="${escHtml(r)}">${escHtml(r)}</button>`).join('')}
          </div>
          <input type="text" id="epInputNote" class="ios-input" placeholder="补充说明（选填，如疼痛部位/程度）" value="${escHtml(noteVal)}" />
        </div>
        <div class="glass-subcard" style="padding:10px 12px;font-size:12px;line-height:1.5;border:1px solid var(--rose);background:var(--rose-soft);color:var(--ink-primary);">
          安全提示：临时追加芬太尼贴建议经主治医生确认剂量；避开热源并核对旧贴是否已撕除。若出现明显嗜睡、意识模糊或呼吸变慢，请立即就医。
        </div>
        <button type="button" id="btnConfirmExtraPatch" class="ios-btn ios-btn-fentanyl">确认追加芬太尼贴</button>
      `);
      const dBody = document.getElementById('dialogSheetBody');
      const syncFields = () => {
        const tEl = dBody.querySelector('#epInputTime'); if (tEl) timeVal = tEl.value || timeVal;
        const sEl = dBody.querySelector('#epSelectSite'); if (sEl) selectedSite = sEl.value;
        const nEl = dBody.querySelector('#epInputNote'); if (nEl) noteVal = nEl.value;
      };
      dBody.querySelectorAll('[data-ep-dose]').forEach((b) => b.addEventListener('click', () => {
        syncFields(); selectedDose = Number(b.dataset.epDose); renderExtraBody();
      }));
      dBody.querySelectorAll('[data-ep-reason]').forEach((b) => b.addEventListener('click', () => {
        syncFields(); selectedReason = selectedReason === b.dataset.epReason ? '' : b.dataset.epReason; renderExtraBody();
      }));
      dBody.querySelector('#btnConfirmExtraPatch').addEventListener('click', () => {
        syncFields();
        const combinedReason = [selectedReason.trim(), noteVal.trim()].filter(Boolean).join(' · ');
        const patch = {
          id: `ep_${Date.now()}_${Math.floor(100 + Math.random() * 900)}`,
          time: timeVal || getNowHM(),
          doseMg: selectedDose,
          site: selectedSite,
          reason: combinedReason,
          removed: false,
          removedAt: ''
        };
        closeSheet('dialogSheetBackdrop');
        onConfirm(patch);
      });
    };
    renderExtraBody();
  }

  function openDayDetailSheet(dateKey) {
    const sch = getCycleSchedule();
    const role = getEtoposideDayRole(dateKey, sch);
    const fen = getFentanylStatus(dateKey);
    const draft = normalizeRecord(JSON.parse(JSON.stringify(appState.dailyRecords[dateKey] || createEmptyDay())));

    const renderBody = () => {
      const body = document.getElementById('daySheetBody');
      const capBtns = [0, 1, 2, 3].map((i) => `<button type="button" class="chip-btn ${draft.capsules[i] ? 'active-etoposide' : ''}" style="flex:1;justify-content:center;flex-direction:column;height:auto;padding:8px 4px;line-height:1.25;" data-mcap="${i}"><span>第${i + 1}粒${draft.capsules[i] ? '✓' : ''}</span>${draft.capsules[i] && draft.capsuleTimes[i] ? `<span class="tabular" style="font-size:10px;opacity:0.88;">${escHtml(draft.capsuleTimes[i])}</span>` : ''}</button>`).join('');
      const patBtns = [0, 1].map((i) => `<button type="button" class="chip-btn ${draft.patches[i] ? 'active' : ''}" style="flex:1;justify-content:center;flex-direction:column;height:auto;padding:8px 4px;line-height:1.25;${draft.patches[i] ? 'background:var(--fentanyl);' : ''}" data-mpat="${i}"><span>第${i + 1}片(2.5mg)${draft.patches[i] ? '✓' : ''}</span>${draft.patches[i] && draft.patchTimes[i] ? `<span class="tabular" style="font-size:10px;opacity:0.88;">${escHtml(draft.patchTimes[i])}</span>` : ''}</button>`).join('');
      const symBtns = SYMPTOM_TAGS.map((t) => `<button type="button" class="chip-btn ${draft.symptoms.includes(t) ? 'active-etoposide' : ''}" data-msym="${escHtml(t)}">${escHtml(t)}</button>`).join('');
      const siteOpts = [`<option value="">选择贴敷部位（建议：${escHtml(fen.recommendedSite)}）</option>`, ...PATCH_SITES.map((s) => `<option value="${escHtml(s)}" ${draft.patchSite === s ? 'selected' : ''}>${escHtml(s)}</option>`)].join('');
      const capUnifiedTime = (draft.capsuleTimes.find((t) => /^\d{1,2}:\d{2}$/.test(t || '')) || appState.etoposideReminderTime || '20:00');
      const patUnifiedTime = (draft.patchTimes.find((t) => /^\d{1,2}:\d{2}$/.test(t || '')) || getNowHM());
      const dayTotalDose = draft.patches.filter(Boolean).length * 2.5 + draft.extraPatches.reduce((s, p) => s + (p.doseMg || 0), 0);

      const extraListHtml = draft.extraPatches.map((ep, idx) => `
        <div class="list-row" style="padding:8px 10px;gap:8px;flex-wrap:wrap;">
          <div style="min-width:120px;flex:1;">
            <div style="font-size:12.5px;font-weight:700;color:${ep.removed ? 'var(--ink-tertiary)' : 'var(--fentanyl)'};">追加 ${fmtMetric(ep.doseMg)}mg${ep.removed ? '（已揭除）' : '（贴敷中）'}</div>
            <div class="muted-text" style="font-size:11px;">${escHtml([ep.site, ep.reason].filter(Boolean).join(' · ') || '临时追加')}</div>
          </div>
          <input type="time" class="ios-input tabular" style="width:108px;min-height:32px;font-size:12.5px;padding:3px 6px;" data-mep-time="${idx}" value="${escHtml(ep.time || getNowHM())}" />
          <button type="button" class="pill pill-sage" style="border:none;cursor:pointer;" data-mep-toggle="${idx}">${ep.removed ? '恢复' : '揭除'}</button>
          <button type="button" style="border:none;background:none;color:var(--ink-tertiary);font-size:14px;cursor:pointer;" data-mep-del="${idx}">✕</button>
        </div>
      `).join('');

      body.innerHTML = `
        <div class="sheet-handle"></div>
        <div class="sec-head">
          <div>
            <span class="pill ${role.isSkippedDay ? 'pill-blood' : role.isMedDay ? 'pill-etoposide' : 'pill-neutral'}">${role.label}</span>
            <h3 class="sec-title" style="margin-top:6px;">${dateKey} · ${formatChineseMDW(dateKey)}</h3>
          </div>
          <button type="button" class="glass-icon-btn round-only" id="btnCloseDaySheet">✕</button>
        </div>

        <div style="display:flex;flex-direction:column;gap:8px;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <strong style="font-size:14px;">依托泊苷胶囊 (4粒)</strong>
            <button type="button" id="btnModalAllCap" style="border:none;background:none;color:var(--etoposide);font-weight:700;font-size:13px;cursor:pointer;">${draft.capsules.every(Boolean) ? '清空' : '全选4粒'}</button>
          </div>
          <div style="display:flex;gap:6px;">${capBtns}</div>
          ${draft.capsules.some(Boolean) ? `
            <div class="list-row" style="padding:8px 12px;">
              <span style="font-size:12.5px;font-weight:600;">实际服药时间（统一更新已勾选粒数）</span>
              <input type="time" id="inputModalCapTime" class="ios-input tabular" style="width:118px;min-height:36px;font-size:13px;" value="${escHtml(capUnifiedTime)}" />
            </div>
          ` : ''}
          <label class="list-row" style="cursor:pointer;background:${draft.etoposideSkipped ? 'var(--blood-soft)' : 'var(--glass-sub)'};">
            <span style="font-size:13px;font-weight:600;color:${draft.etoposideSkipped ? 'var(--blood)' : 'var(--ink-primary)'};">当日未按时服用（暂停 · 疗程自动后延）</span>
            <input type="checkbox" id="chkModalSkip" ${draft.etoposideSkipped ? 'checked' : ''} style="width:19px;height:19px;accent-color:var(--blood);" />
          </label>
          ${draft.etoposideSkipped ? `<input type="text" id="inputModalSkipReason" class="ios-input" placeholder="暂停原因（如：身体不适、白细胞偏低）" value="${escHtml(draft.etoposideSkipReason)}" />` : ''}
        </div>

        <div style="display:flex;flex-direction:column;gap:8px;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <strong style="font-size:14px;">芬太尼透皮贴 (2.5mg × 2片)</strong>
            <button type="button" id="btnModalAllPat" style="border:none;background:none;color:var(--fentanyl);font-weight:700;font-size:13px;cursor:pointer;">贴好2片</button>
          </div>
          <div style="display:flex;gap:6px;">${patBtns}</div>
          ${draft.patches.some(Boolean) ? `
            <div class="list-row" style="padding:8px 12px;">
              <span style="font-size:12.5px;font-weight:600;">实际换贴时间（精确计算 72h 倒计时）</span>
              <input type="time" id="inputModalPatchTime" class="ios-input tabular" style="width:118px;min-height:36px;font-size:13px;" value="${escHtml(patUnifiedTime)}" />
            </div>
          ` : ''}
          <select id="selModalSite" class="ios-select" style="font-size:13.5px;">${siteOpts}</select>
          <div class="glass-subcard" style="display:flex;flex-direction:column;gap:8px;border:1px solid rgba(123,93,155,0.28);background:var(--fentanyl-soft);">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;">
              <div>
                <div style="font-size:12.5px;font-weight:700;color:var(--fentanyl);">临时追加芬太尼贴（不影响常规 72h 周期）</div>
                <div class="muted-text" style="font-size:11px;">${draft.extraPatches.length ? `当日已追加 ${draft.extraPatches.length} 贴 · 总贴敷 ${fmtMetric(dayTotalDose)}mg` : '疼痛加剧需临时多贴时在此记录'}</div>
              </div>
              <button type="button" id="btnModalAddExtra" class="pill pill-fentanyl" style="border:none;cursor:pointer;font-weight:700;white-space:nowrap;">+ 追加一贴</button>
            </div>
            ${extraListHtml}
          </div>
        </div>

        <div class="glass-subcard" style="display:flex;flex-direction:column;gap:9px;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <label style="display:flex;align-items:center;gap:8px;font-weight:700;font-size:14px;cursor:pointer;">
              <input type="checkbox" id="chkModalBlood" ${draft.bloodTest ? 'checked' : ''} style="width:18px;height:18px;accent-color:var(--blood);" />
              当日已完成抽血检查
            </label>
            <button type="button" id="btnModalOpenScan" style="border:none;background:none;color:var(--blood);font-weight:700;font-size:12.5px;cursor:pointer;">解析化验单 ›</button>
          </div>
          <div class="btn-row-2">
            <input type="number" step="0.01" id="inWbc" class="ios-input tabular" placeholder="白细胞 WBC" value="${draft.wbc ?? ''}" />
            <input type="number" step="0.01" id="inAnc" class="ios-input tabular" placeholder="中性粒 ANC" value="${draft.anc ?? ''}" />
            <input type="number" step="1" id="inPlt" class="ios-input tabular" placeholder="血小板 PLT" value="${draft.plt ?? ''}" />
            <input type="number" step="1" id="inHgb" class="ios-input tabular" placeholder="血红蛋白 HGB" value="${draft.hgb ?? ''}" />
          </div>
          <input type="text" id="inBloodNotes" class="ios-input" placeholder="血检补充备注（选填）" value="${escHtml(draft.bloodNotes)}" />
        </div>

        <div style="display:flex;flex-direction:column;gap:7px;">
          <strong style="font-size:14px;">当日身体状态标签</strong>
          <div class="wrap-tags">${symBtns}</div>
        </div>

        <textarea id="inDayNote" class="ios-textarea" placeholder="饮食、睡眠、疼痛控制或医生嘱咐备注...">${escHtml(draft.note)}</textarea>

        <button type="button" id="btnSaveDaySheet" class="ios-btn ios-btn-etoposide">保存当日记录并更新疗程</button>
      `;

      body.querySelector('#btnCloseDaySheet').addEventListener('click', () => closeSheet('daySheetBackdrop'));
      body.querySelectorAll('[data-mcap]').forEach((b) => b.addEventListener('click', () => {
        const idx = Number(b.dataset.mcap);
        draft.capsules[idx] = !draft.capsules[idx];
        draft.capsuleTimes[idx] = draft.capsules[idx] ? (draft.capsuleTimes[idx] || appState.etoposideReminderTime || '20:00') : '';
        if (draft.capsules.some(Boolean)) { draft.etoposideSkipped = false; draft.etoposideSkipReason = ''; }
        renderBody();
      }));
      body.querySelector('#btnModalAllCap').addEventListener('click', () => {
        const all = draft.capsules.every(Boolean);
        draft.capsules = all ? [false, false, false, false] : [true, true, true, true];
        draft.capsuleTimes = all ? ['', '', '', ''] : draft.capsuleTimes.map((t) => t || appState.etoposideReminderTime || '20:00');
        if (!all) { draft.etoposideSkipped = false; draft.etoposideSkipReason = ''; }
        renderBody();
      });
      body.querySelector('#chkModalSkip').addEventListener('change', (e) => {
        draft.etoposideSkipped = e.target.checked;
        if (draft.etoposideSkipped) { draft.capsules = [false, false, false, false]; draft.capsuleTimes = ['', '', '', '']; }
        else draft.etoposideSkipReason = '';
        renderBody();
      });
      body.querySelectorAll('[data-mpat]').forEach((b) => b.addEventListener('click', () => {
        const idx = Number(b.dataset.mpat);
        draft.patches[idx] = !draft.patches[idx];
        draft.patchTimes[idx] = draft.patches[idx] ? (draft.patchTimes[idx] || getNowHM()) : '';
        if (draft.patches.some(Boolean) && !draft.patchSite) draft.patchSite = fen.recommendedSite;
        renderBody();
      }));
      body.querySelector('#btnModalAllPat').addEventListener('click', () => {
        draft.patches = [true, true];
        draft.patchTimes = draft.patchTimes.map((t) => t || getNowHM());
        if (!draft.patchSite) draft.patchSite = fen.recommendedSite;
        renderBody();
      });
      body.querySelector('#selModalSite').addEventListener('change', (e) => { draft.patchSite = e.target.value; });
      const capTimeEl = body.querySelector('#inputModalCapTime');
      if (capTimeEl) capTimeEl.addEventListener('change', (e) => {
        if (!e.target.value) return;
        draft.capsuleTimes = draft.capsules.map((on, i) => on ? e.target.value : draft.capsuleTimes[i]);
        renderBody();
      });
      const patTimeEl = body.querySelector('#inputModalPatchTime');
      if (patTimeEl) patTimeEl.addEventListener('change', (e) => {
        if (!e.target.value) return;
        draft.patchTimes = draft.patches.map((on, i) => on ? e.target.value : draft.patchTimes[i]);
        renderBody();
      });
      body.querySelector('#btnModalAddExtra').addEventListener('click', () => {
        openAddExtraPatchDialog(dateKey, fen.recommendedSite, (newPatch) => {
          draft.extraPatches.push(newPatch);
          renderBody();
        });
      });
      body.querySelectorAll('[data-mep-time]').forEach((inp) => inp.addEventListener('change', () => {
        const idx = Number(inp.dataset.mepTime);
        if (inp.value && draft.extraPatches[idx]) draft.extraPatches[idx].time = inp.value;
      }));
      body.querySelectorAll('[data-mep-toggle]').forEach((b) => b.addEventListener('click', () => {
        const idx = Number(b.dataset.mepToggle);
        const ep = draft.extraPatches[idx];
        if (!ep) return;
        ep.removed = !ep.removed;
        ep.removedAt = ep.removed ? `${dateKey} ${getNowHM()}` : '';
        renderBody();
      }));
      body.querySelectorAll('[data-mep-del]').forEach((b) => b.addEventListener('click', () => {
        draft.extraPatches.splice(Number(b.dataset.mepDel), 1);
        renderBody();
      }));
      body.querySelectorAll('[data-msym]').forEach((b) => b.addEventListener('click', () => {
        const s = b.dataset.msym;
        const i = draft.symptoms.indexOf(s);
        if (i >= 0) draft.symptoms.splice(i, 1); else draft.symptoms.push(s);
        renderBody();
      }));
      body.querySelector('#btnModalOpenScan').addEventListener('click', () => {
        closeSheet('daySheetBackdrop');
        openLabScannerSheet(dateKey);
      });
      body.querySelector('#btnSaveDaySheet').addEventListener('click', () => {
        const capTEl = body.querySelector('#inputModalCapTime');
        if (capTEl && capTEl.value) draft.capsuleTimes = draft.capsules.map((on, i) => on ? capTEl.value : draft.capsuleTimes[i]);
        const patTEl = body.querySelector('#inputModalPatchTime');
        if (patTEl && patTEl.value) draft.patchTimes = draft.patches.map((on, i) => on ? patTEl.value : draft.patchTimes[i]);
        body.querySelectorAll('[data-mep-time]').forEach((inp) => {
          const idx = Number(inp.dataset.mepTime);
          if (inp.value && draft.extraPatches[idx]) draft.extraPatches[idx].time = inp.value;
        });
        const skipReasonEl = body.querySelector('#inputModalSkipReason');
        if (skipReasonEl) draft.etoposideSkipReason = skipReasonEl.value.trim();
        const parseNum = (id) => { const v = body.querySelector(id).value.trim(); return v === '' ? null : Number(v); };
        draft.wbc = parseNum('#inWbc');
        draft.anc = parseNum('#inAnc');
        draft.plt = parseNum('#inPlt');
        draft.hgb = parseNum('#inHgb');
        draft.bloodNotes = body.querySelector('#inBloodNotes').value.trim();
        draft.bloodTest = body.querySelector('#chkModalBlood').checked || draft.wbc !== null || draft.anc !== null || draft.plt !== null || draft.hgb !== null;
        if (draft.bloodTest && !draft.bloodTime) draft.bloodTime = getNowHM();
        draft.note = body.querySelector('#inDayNote').value.trim();

        // Sync core metrics to labMetrics
        const map = new Map((draft.labMetrics || []).map((m) => [m.metricName, m]));
        const upsertCore = (name, val, unit, lo, hi) => {
          if (val !== null) {
            const prev = map.get(name);
            const usePrevRef = prev && prev.refFromReport;
            const rLo = usePrevRef ? prev.refLow : lo;
            const rHi = usePrevRef ? prev.refHigh : hi;
            const rText = usePrevRef ? prev.refText : formatRefRange(lo, hi);
            const flag = computeLabFlag(val, false, prev ? prev.flag : '', rLo, rHi);
            map.set(name, { metricName: name, value: val, notApplicable: false, unit, refLow: rLo, refHigh: rHi, refText: rText, refFromReport: Boolean(usePrevRef), flag });
          }
        };
        upsertCore(METRIC_WBC, draft.wbc, '×10⁹/L', 3.5, 9.5);
        upsertCore(METRIC_ANC, draft.anc, '×10⁹/L', 1.8, 6.3);
        upsertCore(METRIC_PLT, draft.plt, '×10⁹/L', 125, 350);
        upsertCore(METRIC_HGB, draft.hgb, 'g/L', 115, 150);
        draft.labMetrics = Array.from(map.values());

        appState.dailyRecords[dateKey] = normalizeRecord(draft);
        Store.save(`保存 ${dateKey} 详细记录`);
        closeSheet('daySheetBackdrop');
        showToast(`${dateKey} 记录已保存`);
        renderApp();
      });
    };

    renderBody();
    openSheet('daySheetBackdrop');
  }

  // -------------------- Lab Report Multi-Screenshot Continuous Scanner Sheet --------------------
  function openLabScannerSheet(initialDateKey) {
    labScanState = {
      dateKey: initialDateKey || getTodayStr(),
      dateLocked: false,
      altDate: null,
      sources: [],
      drafts: [],
      rawText: '',
      isOcrRunning: false,
      ocrIndex: 0,
      ocrTotal: 0,
      statusNote: ''
    };
    renderLabScannerSheet();
    openSheet('labSheetBackdrop');
  }

  function applyParsedBatchToScan(res, sourceTag) {
    if (res.detectedDate) {
      if (!labScanState.dateLocked) {
        labScanState.dateKey = res.detectedDate;
        labScanState.dateLocked = true;
      } else if (res.detectedDate !== labScanState.dateKey) {
        labScanState.altDate = res.detectedDate;
      }
    }
    const merged = mergeLabDrafts(labScanState.drafts, res.metrics, sourceTag);
    labScanState.drafts = merged.merged;
    labScanState.sources.push({ label: sourceTag, added: merged.added, dedup: merged.deduped });
    if (res.rawText && res.rawText.trim()) {
      labScanState.rawText = labScanState.rawText
        ? `${labScanState.rawText}\n\n── ${sourceTag} ──\n${res.rawText.trim()}`
        : `── ${sourceTag} ──\n${res.rawText.trim()}`;
    }
    return merged;
  }

  function scoreLabParseResult(res) {
    if (!res || !Array.isArray(res.metrics) || !res.metrics.length) return -1;
    let known = 0, reportRefs = 0, reviews = 0;
    for (const m of res.metrics) {
      if (matchKnownSpec(m.metricName)) known++;
      if (m.refFromReport) reportRefs++;
      if (m.needsReview) reviews++;
    }
    return known * 10 + res.metrics.length * 2 + reportRefs * 3 - reviews * 2;
  }

  function renderLabScannerSheet() {
    const body = document.getElementById('labSheetBody');
    const historyNames = getAllMetricNames().filter((n) => !labScanState.drafts.some((d) => d.metricName === n));
    const hasAny = labScanState.sources.length > 0 || labScanState.drafts.length > 0;
    const totalDrafts = labScanState.drafts.length;
    const reviewCount = labScanState.drafts.filter((d) => !d.notApplicable && d.needsReview).length;
    const hospitalRefCount = labScanState.drafts.filter((d) => d.refFromReport).length;
    const autoOkCount = Math.max(0, totalDrafts - reviewCount);

    const verifyBannerHtml = totalDrafts ? `
      <div class="glass-subcard" style="display:flex;flex-direction:column;gap:4px;padding:10px 12px;border:1px solid ${reviewCount ? 'var(--blood)' : 'var(--sage)'};background:${reviewCount ? 'var(--blood-soft)' : 'var(--sage-soft)'};">
        <div style="font-size:13px;font-weight:700;color:${reviewCount ? 'var(--blood)' : 'var(--sage)'};">
          ${reviewCount ? `已自动核对 ${autoOkCount} / ${totalDrafts} 项 · 仅 ${reviewCount} 项建议确认` : `已自动核对 ${totalDrafts} / ${totalDrafts} 项 ✓`}
        </div>
        <div class="muted-text" style="font-size:11.5px;color:var(--ink-secondary);">
          ${hospitalRefCount ? `已同步提取 ${hospitalRefCount} 项本院参考值（不同医院标准各自独立保存）` : '未检测到纸面参考范围，已暂用默认标准（可在每张卡片手动修改）'}
        </div>
      </div>
    ` : '';

    const draftsHtml = labScanState.drafts.map((d, i) => {
      const refShown = d.refText || formatRefRange(d.refLow, d.refHigh);
      const isWarn = !d.notApplicable && d.needsReview;
      return `
      <div class="glass-subcard" style="display:flex;flex-direction:column;gap:8px;padding:11px 12px;${isWarn ? 'border:1px solid var(--blood);' : ''}">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;">
          <div style="display:flex;align-items:center;gap:5px;flex:1;min-width:0;flex-wrap:wrap;">
            <input type="text" class="ios-input" style="min-height:34px;padding:4px 9px;font-size:13.5px;font-weight:700;flex:1;min-width:110px;" data-name-draft="${i}" value="${escHtml(d.metricName)}" />
            ${d.sourceTag ? `<span class="pill pill-neutral" style="padding:2px 7px;font-size:10.5px;">${escHtml(d.sourceTag)}</span>` : ''}
            ${isWarn ? `<span class="pill pill-blood" style="padding:2px 7px;font-size:10.5px;" data-warn-draft="${i}">请核对</span>` : ''}
            <span data-flag-draft="${i}" style="color:var(--rose);font-weight:700;">${!d.notApplicable && d.flag ? (d.flag === 'H' ? '偏高↑' : '偏低↓') : ''}</span>
          </div>
          <button type="button" style="border:none;background:none;color:var(--ink-tertiary);font-size:15px;cursor:pointer;" data-del-draft="${i}">✕</button>
        </div>
        <div style="display:flex;gap:8px;align-items:center;">
          <input type="text" inputmode="decimal" class="ios-input tabular" style="min-height:40px;font-size:14px;" data-val-draft="${i}" ${d.notApplicable ? 'disabled value="不适用"' : `value="${d.value ?? ''}" placeholder="数值 (${escHtml(d.unit)})"`} />
          <button type="button" class="chip-btn ${d.notApplicable ? 'active' : ''}" data-na-draft="${i}" style="height:40px;">${d.notApplicable ? '不适用 ✓' : '不适用'}</button>
        </div>
        <div style="display:flex;gap:8px;align-items:center;">
          <span data-ref-label="${i}" style="font-size:11.5px;font-weight:600;white-space:nowrap;color:${d.refFromReport ? 'var(--sage)' : 'var(--ink-tertiary)'};">${d.refFromReport ? '本院参考' : '默认参考'}</span>
          <input type="text" class="ios-input tabular" style="min-height:32px;padding:3px 9px;font-size:12px;flex:1;" data-ref-draft="${i}" value="${escHtml(refShown)}" placeholder="如 3.5-9.5 或 <10" />
          ${d.unit ? `<span class="muted-text" style="font-size:11px;white-space:nowrap;">${escHtml(d.unit)}</span>` : ''}
        </div>
      </div>
    `;
    }).join('');

    const sourcesStripHtml = labScanState.sources.length ? `
      <div class="glass-subcard" style="display:flex;flex-direction:column;gap:8px;">
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <span style="font-size:12.5px;font-weight:700;">已连续追加 ${labScanState.sources.length} 份 · 累计 ${labScanState.drafts.length} 项指标</span>
          <button type="button" id="btnClearLabQueue" style="border:none;background:none;color:var(--ink-secondary);font-size:12px;font-weight:600;cursor:pointer;">清空重扫</button>
        </div>
        <div class="chips-scroll" style="padding-bottom:0;">
          ${labScanState.sources.map((s) => `<span class="pill pill-blood" style="font-size:11px;">${escHtml(s.label)} +${s.added}项${s.dedup ? `·去重${s.dedup}` : ''}</span>`).join('')}
        </div>
      </div>
    ` : '';

    const progressPct = labScanState.ocrTotal > 0 ? Math.round((labScanState.ocrIndex / labScanState.ocrTotal) * 100) : 0;

    body.innerHTML = `
      <div class="sheet-handle"></div>
      <div class="sec-head">
        <div>
          <h3 class="sec-title">多图连续识图 · 医院化验单</h3>
          <p class="sec-sub">可一次勾选多张滚动/分页截图，或连续粘贴 iPhone 实况文本，自动追加并去重重叠行</p>
        </div>
        <button type="button" class="glass-icon-btn round-only" id="btnCloseLabSheet">✕</button>
      </div>

      <div class="btn-row-2">
        <label class="ios-btn ios-btn-blood" style="cursor:pointer;">
          ${hasAny ? '+ 继续多选截图追加' : '批量选多张截图'}
          <input type="file" id="inputLabPhoto" accept="image/*" multiple class="hidden" ${labScanState.isOcrRunning ? 'disabled' : ''} />
        </label>
        <button type="button" id="btnLabClipParse" class="ios-btn ios-btn-outline" ${labScanState.isOcrRunning ? 'disabled' : ''}>${hasAny ? '+ 剪贴板追加解析' : '剪贴板实况文本'}</button>
      </div>
      <div class="muted-text" style="font-size:11.5px;line-height:1.45;">
        拍照纸质单小贴士：已升级阴影矫正与按行表格重建；若纸张较皱或反光，用 <strong>iPhone 相册「实况文本」</strong>选中复制后点「剪贴板实况文本」，识别准确率更高更省时。
      </div>

      ${sourcesStripHtml}

      <div class="list-row" style="flex-direction:column;align-items:stretch;gap:6px;">
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <span style="font-size:13.5px;font-weight:600;">本次抽血统一日期</span>
          <input type="date" id="inputLabDate" class="ios-input tabular" style="width:155px;min-height:38px;font-size:13.5px;" value="${labScanState.dateKey}" />
        </div>
        ${labScanState.altDate ? `<button type="button" id="btnUseAltDate" class="pill pill-blood" style="border:none;cursor:pointer;align-self:flex-start;">后续截图检测到另一日期 ${labScanState.altDate} · 点此切换</button>` : ''}
      </div>

      ${labScanState.isOcrRunning ? `
        <div class="glass-subcard" style="display:flex;flex-direction:column;gap:8px;">
          <div style="font-size:13px;color:var(--blood);font-weight:600;">正在连续离线识图第 ${labScanState.ocrIndex} / ${labScanState.ocrTotal} 张（已累计 ${labScanState.drafts.length} 项）...</div>
          <div class="progress-track"><div class="progress-fill" style="width:${progressPct}%;background:var(--blood);"></div></div>
        </div>
      ` : (labScanState.statusNote ? `<div class="glass-subcard" style="padding:9px 12px;font-size:12.5px;color:var(--sage);font-weight:600;">${escHtml(labScanState.statusNote)}</div>` : '')}

      <div style="display:flex;flex-direction:column;gap:6px;">
        <textarea id="labRawTextarea" class="ios-textarea" placeholder="也可在此粘贴一页化验单文字后点下方「追加解析」，不会清空已提取的指标..."></textarea>
        <button type="button" id="btnParseLabTextarea" class="ios-btn ios-btn-outline ios-btn-sm">把上方文字追加解析到列表</button>
      </div>

      ${verifyBannerHtml}
      ${labScanState.drafts.length ? `<div style="display:flex;flex-direction:column;gap:8px;"><strong style="font-size:13.5px;">已累计提取 ${labScanState.drafts.length} 项指标（仅需留意「请核对」标记项）</strong>${draftsHtml}</div>` : ''}

      ${historyNames.length ? `
        <div class="glass-subcard" style="display:flex;flex-direction:column;gap:8px;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <span class="muted-text" style="font-size:12px;">全部截图未包含的历史项目（可标为「不适用」）</span>
            <button type="button" id="btnMarkAllMissingNA" style="border:none;background:none;color:var(--blood);font-weight:700;font-size:12px;cursor:pointer;">全部标为不适用</button>
          </div>
          <div class="wrap-tags">
            ${historyNames.map((n) => `<button type="button" class="chip-btn" style="height:30px;font-size:11.5px;" data-add-na="${escHtml(n)}">+ ${escHtml(n)} (不适用)</button>`).join('')}
          </div>
        </div>
      ` : ''}

      <div class="glass-subcard" style="display:flex;flex-direction:column;gap:8px;">
        <strong style="font-size:13px;">手动补加一项指标</strong>
        <div class="btn-row-2">
          <input type="text" id="inAddMetricName" class="ios-input" style="min-height:38px;font-size:13.5px;" placeholder="指标名（如 CRP）" />
          <input type="number" step="0.01" id="inAddMetricVal" class="ios-input tabular" style="min-height:38px;font-size:13.5px;" placeholder="数值（留空=不适用）" />
        </div>
        <button type="button" id="btnAddCustomMetric" class="ios-btn ios-btn-outline ios-btn-sm">+ 加入待保存列表</button>
      </div>

      <button type="button" id="btnSaveLabDrafts" class="ios-btn ios-btn-blood" ${labScanState.drafts.length && !labScanState.isOcrRunning ? '' : 'disabled'}>保存全部 ${labScanState.drafts.length} 项指标并生成曲线</button>
      ${labScanState.drafts.length ? `<button type="button" id="btnSaveLabContinue" class="ios-btn ios-btn-outline blood-outline ios-btn-sm" ${labScanState.isOcrRunning ? 'disabled' : ''}>保存本次，并继续录入另一天</button>` : ''}
    `;

    body.querySelector('#btnCloseLabSheet').addEventListener('click', () => closeSheet('labSheetBackdrop'));
    body.querySelector('#inputLabDate').addEventListener('change', (e) => {
      if (e.target.value) {
        labScanState.dateKey = e.target.value;
        labScanState.dateLocked = true;
        if (labScanState.altDate === e.target.value) labScanState.altDate = null;
      }
    });

    const btnAlt = body.querySelector('#btnUseAltDate');
    if (btnAlt) btnAlt.addEventListener('click', () => {
      labScanState.dateKey = labScanState.altDate;
      labScanState.dateLocked = true;
      labScanState.altDate = null;
      renderLabScannerSheet();
    });

    const btnClear = body.querySelector('#btnClearLabQueue');
    if (btnClear) btnClear.addEventListener('click', () => {
      openLabScannerSheet(labScanState.dateKey);
    });

    body.querySelector('#btnLabClipParse').addEventListener('click', async () => {
      try {
        const txt = await navigator.clipboard.readText();
        if (!txt || !txt.trim()) { showToast('剪贴板为空，请先在相册长按化验单复制文字'); return; }
        const res = parseLabReportText(txt);
        const tag = `实况${labScanState.sources.length + 1}`;
        const m = applyParsedBatchToScan(res, tag);
        labScanState.statusNote = `${tag} 追加 ${m.added} 项` + (m.deduped ? `，自动去重 ${m.deduped} 条重叠行` : '');
        renderLabScannerSheet();
        showToast(m.added ? `已追加 ${m.added} 项指标${m.deduped ? `（去重 ${m.deduped} 项）` : ''}` : (m.deduped ? `已去重合并 ${m.deduped} 项重复指标` : '未自动匹配到标准行，请检查或手动补加'));
      } catch (_) {
        showToast('请长按下方输入框「粘贴」后点击追加解析');
      }
    });

    body.querySelector('#btnParseLabTextarea').addEventListener('click', () => {
      const txt = body.querySelector('#labRawTextarea').value.trim();
      if (!txt) { showToast('请先粘贴化验单文字'); return; }
      const res = parseLabReportText(txt);
      const tag = `文本${labScanState.sources.length + 1}`;
      const m = applyParsedBatchToScan(res, tag);
      labScanState.statusNote = `${tag} 追加 ${m.added} 项` + (m.deduped ? `，自动去重 ${m.deduped} 条重叠行` : '');
      renderLabScannerSheet();
      showToast(m.added ? `成功追加 ${m.added} 项指标` : '未识别到新增指标');
    });

    body.querySelector('#inputLabPhoto').addEventListener('change', async (e) => {
      const files = Array.from(e.target.files || []);
      e.target.value = '';
      if (!files.length) return;
      labScanState.isOcrRunning = true;
      labScanState.ocrIndex = 1;
      labScanState.ocrTotal = files.length;
      renderLabScannerSheet();

      let worker = null;
      let totalAdded = 0;
      let totalDedup = 0;
      try {
        if (!window.Tesseract) {
          await new Promise((resolve, reject) => {
            const s = document.createElement('script');
            s.src = 'https://cdn.jsdelivr.net/npm/tesseract.js@5/dist/tesseract.min.js';
            s.onload = resolve;
            s.onerror = reject;
            document.head.appendChild(s);
          });
        }
        worker = await window.Tesseract.createWorker('chi_sim+eng');
        if (typeof worker.setParameters === 'function') {
          await worker.setParameters({
            tessedit_pageseg_mode: '6',
            preserve_interword_spaces: '1'
          });
        }
        for (let idx = 0; idx < files.length; idx++) {
          labScanState.ocrIndex = idx + 1;
          renderLabScannerSheet();
          let target = files[idx];
          try {
            target = await preprocessReportImageForOcr(files[idx]);
          } catch (_) {}
          const rec = await worker.recognize(target);
          const data = (rec && rec.data) || {};
          const textRes = parseLabReportText(data.text || '');
          const lineBoxes = Array.isArray(data.lines)
            ? data.lines.filter((l) => l && l.bbox && String(l.text || '').trim()).map((l) => ({
                left: l.bbox.x0, top: l.bbox.y0, right: l.bbox.x1, bottom: l.bbox.y1, text: l.text
              }))
            : [];
          const wordBoxes = Array.isArray(data.words)
            ? data.words.filter((w) => w && w.bbox && String(w.text || '').trim()).map((w) => ({
                left: w.bbox.x0, top: w.bbox.y0, right: w.bbox.x1, bottom: w.bbox.y1, text: w.text
              }))
            : [];
          const candidates = [textRes];
          if (lineBoxes.length) candidates.push(parseLabFromSpatialBoxes(lineBoxes));
          if (wordBoxes.length) candidates.push(parseLabFromSpatialBoxes(wordBoxes));
          let res = textRes;
          let bestScore = scoreLabParseResult(textRes);
          for (const c of candidates) {
            const sc = scoreLabParseResult(c);
            if (sc > bestScore) { bestScore = sc; res = c; }
          }
          const tag = `图${labScanState.sources.length + 1}`;
          const m = applyParsedBatchToScan(res, tag);
          totalAdded += m.added;
          totalDedup += m.deduped;
        }
        labScanState.isOcrRunning = false;
        labScanState.statusNote = `本批识别 ${files.length} 张截图：新增 ${totalAdded} 项` + (totalDedup ? `，自动合并去重 ${totalDedup} 条重叠行` : '');
        renderLabScannerSheet();
        showToast(labScanState.statusNote);
      } catch (_) {
        labScanState.isOcrRunning = false;
        renderLabScannerSheet();
        showToast('离线图片识别加载受网络影响，推荐用 iPhone 相册实况文本复制后点「剪贴板追加解析」');
      } finally {
        if (worker) { try { await worker.terminate(); } catch (_) {} }
      }
    });

    body.querySelectorAll('[data-name-draft]').forEach((inp) => inp.addEventListener('change', () => {
      const idx = Number(inp.dataset.nameDraft);
      const d = labScanState.drafts[idx];
      const clean = inp.value.trim();
      if (clean) {
        d.metricName = clean;
        d.needsReview = evaluateNeedsReview(d.metricName, d.value, d.unit, d.refLow, d.refHigh, d.refFromReport);
        renderLabScannerSheet();
      }
    }));
    body.querySelectorAll('[data-del-draft]').forEach((b) => b.addEventListener('click', () => {
      labScanState.drafts.splice(Number(b.dataset.delDraft), 1);
      renderLabScannerSheet();
    }));
    body.querySelectorAll('[data-na-draft]').forEach((b) => b.addEventListener('click', () => {
      const d = labScanState.drafts[Number(b.dataset.naDraft)];
      d.notApplicable = !d.notApplicable;
      if (d.notApplicable) { d.value = null; d.flag = ''; d.needsReview = false; }
      else { d.needsReview = evaluateNeedsReview(d.metricName, d.value, d.unit, d.refLow, d.refHigh, d.refFromReport); }
      renderLabScannerSheet();
    }));
    body.querySelectorAll('[data-val-draft]').forEach((inp) => inp.addEventListener('input', () => {
      const idx = Number(inp.dataset.valDraft);
      const d = labScanState.drafts[idx];
      const raw = normalizeOcrText(inp.value).trim();
      const v = raw === '' ? null : Number(raw);
      if (v === null || !Number.isNaN(v)) {
        d.value = v;
        d.flag = computeLabFlag(v, false, '', d.refLow, d.refHigh);
        d.needsReview = evaluateNeedsReview(d.metricName, v, d.unit, d.refLow, d.refHigh, d.refFromReport);
        const fEl = body.querySelector(`[data-flag-draft="${idx}"]`);
        if (fEl) fEl.textContent = d.flag === 'H' ? '偏高↑' : d.flag === 'L' ? '偏低↓' : '';
      }
    }));
    body.querySelectorAll('[data-ref-draft]').forEach((inp) => inp.addEventListener('input', () => {
      const idx = Number(inp.dataset.refDraft);
      const d = labScanState.drafts[idx];
      const raw = inp.value.trim();
      if (!raw) {
        d.refText = '';
        d.refLow = null;
        d.refHigh = null;
        d.refFromReport = false;
      } else {
        const parsed = parseReferenceText(raw);
        d.refText = parsed ? parsed.text : raw;
        d.refLow = parsed ? parsed.low : null;
        d.refHigh = parsed ? parsed.high : null;
        d.refFromReport = true;
      }
      d.flag = computeLabFlag(d.value, d.notApplicable, '', d.refLow, d.refHigh);
      d.needsReview = evaluateNeedsReview(d.metricName, d.value, d.unit, d.refLow, d.refHigh, d.refFromReport);
      const lbl = body.querySelector(`[data-ref-label="${idx}"]`);
      if (lbl) {
        lbl.textContent = d.refFromReport ? '本院参考' : '默认参考';
        lbl.style.color = d.refFromReport ? 'var(--sage)' : 'var(--ink-tertiary)';
      }
      const fEl = body.querySelector(`[data-flag-draft="${idx}"]`);
      if (fEl) fEl.textContent = !d.notApplicable && d.flag ? (d.flag === 'H' ? '偏高↑' : '偏低↓') : '';
    }));

    const btnAllNA = body.querySelector('#btnMarkAllMissingNA');
    if (btnAllNA) btnAllNA.addEventListener('click', () => {
      const additions = historyNames.map((n) => {
        const sp = KNOWN_SPECS.find((s) => s.name === n);
        const lo = sp ? sp.lo : null, hi = sp ? sp.hi : null;
        return { metricName: n, value: null, notApplicable: true, unit: sp ? sp.unit : '', refLow: lo, refHigh: hi, refText: formatRefRange(lo, hi), refFromReport: false, flag: '', needsReview: false, sourceTag: '不适用' };
      });
      labScanState.drafts = mergeLabDrafts(labScanState.drafts, additions, '不适用').merged;
      renderLabScannerSheet();
    });

    body.querySelectorAll('[data-add-na]').forEach((b) => b.addEventListener('click', () => {
      const n = b.dataset.addNa;
      const sp = KNOWN_SPECS.find((s) => s.name === n);
      const lo = sp ? sp.lo : null, hi = sp ? sp.hi : null;
      labScanState.drafts = mergeLabDrafts(labScanState.drafts, [{ metricName: n, value: null, notApplicable: true, unit: sp ? sp.unit : '', refLow: lo, refHigh: hi, refText: formatRefRange(lo, hi), refFromReport: false, flag: '', needsReview: false, sourceTag: '不适用' }], '不适用').merged;
      renderLabScannerSheet();
    }));

    body.querySelector('#btnAddCustomMetric').addEventListener('click', () => {
      const rawName = body.querySelector('#inAddMetricName').value.trim();
      const rawVal = normalizeOcrText(body.querySelector('#inAddMetricVal').value).trim();
      if (!rawName) { showToast('请输入指标名称'); return; }
      const sp = matchKnownSpec(rawName);
      const name = sp ? sp.name : rawName;
      const isNA = rawVal === '';
      const val = isNA ? null : Number(rawVal);
      if (!isNA && Number.isNaN(val)) { showToast('请输入有效数值'); return; }
      const lo = sp ? sp.lo : null, hi = sp ? sp.hi : null;
      const flag = computeLabFlag(val, isNA, '', lo, hi);
      labScanState.drafts = mergeLabDrafts(labScanState.drafts, [{ metricName: name, value: val, notApplicable: isNA, unit: sp ? sp.unit : '', refLow: lo, refHigh: hi, refText: formatRefRange(lo, hi), refFromReport: false, flag, needsReview: false, sourceTag: '手动' }], '手动').merged;
      renderLabScannerSheet();
    });

    const saveCurrentBatch = (continueNext) => {
      const dk = labScanState.dateKey;
      const valid = labScanState.drafts.filter((d) => d.metricName && (d.notApplicable || d.value !== null));
      if (!valid.length) return;
      const rec = appState.dailyRecords[dk] ? { ...appState.dailyRecords[dk] } : createEmptyDay();
      const map = new Map((rec.labMetrics || []).map((m) => [m.metricName, m]));
      valid.forEach((d) => {
        const refText = d.refText || formatRefRange(d.refLow, d.refHigh);
        const flag = computeLabFlag(d.value, d.notApplicable, d.flag, d.refLow, d.refHigh);
        map.set(d.metricName, {
          metricName: d.metricName,
          value: d.notApplicable ? null : d.value,
          notApplicable: Boolean(d.notApplicable),
          unit: d.unit || '',
          refLow: d.refLow ?? null,
          refHigh: d.refHigh ?? null,
          refText,
          refFromReport: Boolean(d.refFromReport),
          flag
        });
      });
      rec.labMetrics = Array.from(map.values());
      rec.bloodTest = true;
      if (!rec.bloodTime) rec.bloodTime = getNowHM();
      appState.dailyRecords[dk] = normalizeRecord(rec);
      Store.save(`保存 ${dk} 多图化验单 (${valid.length}项指标)`);

      if (continueNext) {
        openLabScannerSheet(getTodayStr());
        labScanState.statusNote = `已保存 ${dk} 共 ${valid.length} 项，请继续多选或粘贴另一天化验单`;
        renderLabScannerSheet();
        showToast(`已保存 ${dk}（${valid.length}项），可继续录另一天`);
        renderApp();
      } else {
        closeSheet('labSheetBackdrop');
        activeTab = 'blood';
        if (valid[0]) selectedMetricName = valid[0].metricName;
        showToast(`已保存 ${dk} 共 ${valid.length} 项化验指标并更新曲线`);
        renderApp();
      }
    };

    body.querySelector('#btnSaveLabDrafts').addEventListener('click', () => saveCurrentBatch(false));
    const btnCont = body.querySelector('#btnSaveLabContinue');
    if (btnCont) btnCont.addEventListener('click', () => saveCurrentBatch(true));
  }

  // -------------------- Backup Import Preview Dialog --------------------
  function promptImportBackup(rawText) {
    const start = rawText.indexOf('{'), end = rawText.lastIndexOf('}');
    if (start < 0 || end <= start) { showToast('未在文本中找到有效的 JSON 备份数据'); return; }
    let parsed;
    try { parsed = normalizeState(JSON.parse(rawText.slice(start, end + 1))); } catch (_) { showToast('备份格式解析失败，请确认内容完整'); return; }
    const keys = Object.keys(parsed.dailyRecords);
    const totalCap = keys.reduce((s, k) => s + parsed.dailyRecords[k].capsules.filter(Boolean).length, 0);
    const totalBlood = keys.filter((k) => parsed.dailyRecords[k].bloodTest).length;

    openDialogSheet(`
      <div class="sheet-handle"></div>
      <div class="sec-head">
        <div>
          <h3 class="sec-title">已识别到可导入的数据备份</h3>
          <p class="sec-sub">兼容安卓版「暖程药记」与原网页版备份</p>
        </div>
        <button type="button" class="glass-icon-btn round-only" data-close-dialog>✕</button>
      </div>
      <div class="glass-subcard" style="font-size:13.5px;line-height:1.65;">
        第一疗程起始日：<strong class="tabular">${parsed.cycle1Start}</strong><br/>
        包含记录天数：<strong class="tabular">${keys.length} 天</strong>（依托泊苷 ${totalCap} 粒 · 抽血 ${totalBlood} 次）
      </div>
      <button type="button" id="btnConfirmMerge" class="ios-btn ios-btn-etoposide">智能合并导入（推荐 · 不丢现有记录）</button>
      <button type="button" id="btnConfirmOverwrite" class="ios-btn ios-btn-outline">完整覆盖恢复（与备份完全一致）</button>
    `);

    document.getElementById('btnConfirmMerge').addEventListener('click', () => {
      Store.save('导入前自动备份');
      const merged = { ...appState.dailyRecords };
      keys.forEach((dk) => {
        const old = merged[dk];
        const inc = parsed.dailyRecords[dk];
        if (!old) merged[dk] = inc;
        else {
          const caps = [0, 1, 2, 3].map((i) => old.capsules[i] || inc.capsules[i]);
          const pats = [0, 1].map((i) => old.patches[i] || inc.patches[i]);
          const lm = new Map((old.labMetrics || []).map((m) => [m.metricName, m]));
          (inc.labMetrics || []).forEach((m) => {
            const prev = lm.get(m.metricName);
            if (!prev) {
              lm.set(m.metricName, m);
            } else {
              const keepVal = m.value !== null ? m.value : prev.value;
              const keepNA = m.value !== null ? false : (prev.value !== null ? false : (prev.notApplicable || m.notApplicable));
              const preferIncRef = (!prev.refFromReport && m.refFromReport) || (!prev.refText && Boolean(m.refText));
              const refLow = preferIncRef ? m.refLow : (prev.refLow !== null ? prev.refLow : m.refLow);
              const refHigh = preferIncRef ? m.refHigh : (prev.refHigh !== null ? prev.refHigh : m.refHigh);
              const refText = preferIncRef ? m.refText : (prev.refText || m.refText || formatRefRange(refLow, refHigh));
              const refFromReport = Boolean(prev.refFromReport || m.refFromReport);
              lm.set(m.metricName, {
                metricName: m.metricName,
                value: keepNA ? null : keepVal,
                notApplicable: keepNA,
                unit: m.unit || prev.unit || '',
                refLow,
                refHigh,
                refText,
                refFromReport,
                flag: computeLabFlag(keepNA ? null : keepVal, keepNA, m.flag || prev.flag, refLow, refHigh)
              });
            }
          });
          merged[dk] = normalizeRecord({
            ...old,
            capsules: caps,
            capsuleTimes: [0, 1, 2, 3].map((i) => inc.capsuleTimes[i] || old.capsuleTimes[i]),
            etoposideSkipped: caps.some(Boolean) ? false : (old.etoposideSkipped || inc.etoposideSkipped),
            etoposideSkipReason: inc.etoposideSkipReason || old.etoposideSkipReason,
            patches: pats,
            patchTimes: [0, 1].map((i) => inc.patchTimes[i] || old.patchTimes[i]),
            patchSite: inc.patchSite || old.patchSite,
            extraPatches: mergeExtraPatches(old.extraPatches, inc.extraPatches),
            bloodTest: old.bloodTest || inc.bloodTest,
            bloodNotes: old.bloodNotes && inc.bloodNotes && old.bloodNotes !== inc.bloodNotes ? `${old.bloodNotes}；${inc.bloodNotes}` : (inc.bloodNotes || old.bloodNotes),
            labMetrics: Array.from(lm.values()),
            symptoms: Array.from(new Set([...old.symptoms, ...inc.symptoms])),
            note: old.note && inc.note && old.note !== inc.note ? `${old.note}；${inc.note}` : (inc.note || old.note)
          });
        }
      });
      appState = { ...parsed, dailyRecords: merged };
      Store.save('智能合并导入备份');
      closeSheet('dialogSheetBackdrop');
      showToast(`已智能合并 ${keys.length} 天记录`);
      renderApp();
    });

    document.getElementById('btnConfirmOverwrite').addEventListener('click', () => {
      Store.save('覆盖导入前自动备份');
      appState = parsed;
      Store.save('完整覆盖恢复备份');
      closeSheet('dialogSheetBackdrop');
      showToast(`已完整恢复 ${keys.length} 天记录`);
      renderApp();
    });
  }

  // =========================================================================
  // 10. Event Binding
  // =========================================================================
  function bindViewEvents() {
    const today = getTodayStr();
    const sch = getCycleSchedule();

    const btnDismiss = document.getElementById('btnDismissInstall');
    if (btnDismiss) btnDismiss.addEventListener('click', () => { localStorage.setItem(STORAGE_INSTALL_DISMISSED, '1'); renderApp(); });

    const btnPostpone = document.getElementById('btnPostponePast');
    if (btnPostpone) btnPostpone.addEventListener('click', () => {
      const past = findUnrecordedPastMedDates(today, sch);
      past.forEach((d) => {
        const r = appState.dailyRecords[d] ? { ...appState.dailyRecords[d] } : createEmptyDay();
        r.etoposideSkipped = true;
        r.etoposideSkipReason = '病情波动暂缓服药';
        appState.dailyRecords[d] = r;
      });
      Store.save(`顺延前 ${past.length} 天未服至今日`);
      showToast(`已将前 ${past.length} 天记为未服，整体疗程顺延至今日继续`);
      renderApp();
    });

    document.querySelectorAll('[data-cap-idx]').forEach((b) => b.addEventListener('click', () => {
      const idx = Number(b.dataset.capIdx);
      const r = appState.dailyRecords[today] ? { ...appState.dailyRecords[today] } : createEmptyDay();
      r.capsules = [...r.capsules]; r.capsuleTimes = [...r.capsuleTimes];
      r.capsules[idx] = !r.capsules[idx];
      r.capsuleTimes[idx] = r.capsules[idx] ? getNowHM() : '';
      if (r.capsules.some(Boolean)) { r.etoposideSkipped = false; r.etoposideSkipReason = ''; }
      appState.dailyRecords[today] = r;
      Store.save(`打卡今日依托泊苷第${idx + 1}粒`);
      renderApp();
    }));

    const btnAllCap = document.getElementById('btnAllCapsToday');
    if (btnAllCap) btnAllCap.addEventListener('click', () => {
      const r = appState.dailyRecords[today] ? { ...appState.dailyRecords[today] } : createEmptyDay();
      const all = r.capsules.every(Boolean);
      r.capsules = all ? [false, false, false, false] : [true, true, true, true];
      r.capsuleTimes = all ? ['', '', '', ''] : r.capsuleTimes.map((t) => t || getNowHM());
      if (!all) { r.etoposideSkipped = false; r.etoposideSkipReason = ''; }
      appState.dailyRecords[today] = r;
      Store.save(all ? '撤销今日4粒依托泊苷' : '一键打卡今日4粒依托泊苷');
      showToast(all ? '已撤销今日 4 粒打卡' : '今晚 4 粒依托泊苷已全部完成');
      renderApp();
    });

    const btnSkipToday = document.getElementById('btnSkipToday');
    if (btnSkipToday) btnSkipToday.addEventListener('click', () => openSkipReasonDialog(today));

    const btnResumeToday = document.getElementById('btnResumeToday');
    if (btnResumeToday) btnResumeToday.addEventListener('click', () => {
      const r = appState.dailyRecords[today] ? { ...appState.dailyRecords[today] } : createEmptyDay();
      r.etoposideSkipped = false; r.etoposideSkipReason = '';
      appState.dailyRecords[today] = r;
      Store.save('恢复今日依托泊苷服药日');
      showToast('已恢复今日为服药日');
      renderApp();
    });

    document.querySelectorAll('[data-patch-idx]').forEach((b) => b.addEventListener('click', () => {
      const idx = Number(b.dataset.patchIdx);
      const r = appState.dailyRecords[today] ? { ...appState.dailyRecords[today] } : createEmptyDay();
      r.patches = [...r.patches]; r.patchTimes = [...r.patchTimes];
      r.patches[idx] = !r.patches[idx];
      r.patchTimes[idx] = r.patches[idx] ? getNowHM() : '';
      if (r.patches.some(Boolean) && !r.patchSite) r.patchSite = getFentanylStatus(today).recommendedSite;
      appState.dailyRecords[today] = r;
      Store.save(`打卡今日芬太尼第${idx + 1}片`);
      renderApp();
    }));

    const btnAllPat = document.getElementById('btnAllPatchesToday');
    if (btnAllPat) btnAllPat.addEventListener('click', () => {
      const r = appState.dailyRecords[today] ? { ...appState.dailyRecords[today] } : createEmptyDay();
      const nowHM = getNowHM();
      r.patches = [true, true];
      r.patchTimes = r.patchTimes.map((t) => t || nowHM);
      if (!r.patchSite) r.patchSite = getFentanylStatus(today).recommendedSite;
      appState.dailyRecords[today] = r;
      Store.save('一键打卡今日芬太尼2片');
      showToast(`今日 2 片芬太尼已打卡 (${nowHM})，72 小时后换贴`);
      renderApp();
    });

    const siteSel = document.getElementById('todaySiteSelect');
    if (siteSel) siteSel.addEventListener('change', (e) => {
      const r = appState.dailyRecords[today] ? { ...appState.dailyRecords[today] } : createEmptyDay();
      r.patchSite = e.target.value;
      appState.dailyRecords[today] = r;
      Store.save('更新今日芬太尼部位');
      renderApp();
    });

    const btnAddExtraToday = document.getElementById('btnAddExtraPatchToday');
    if (btnAddExtraToday) btnAddExtraToday.addEventListener('click', () => {
      openAddExtraPatchDialog(today, getFentanylStatus(today).recommendedSite, (newPatch) => {
        const r = normalizeRecord(appState.dailyRecords[today] ? JSON.parse(JSON.stringify(appState.dailyRecords[today])) : createEmptyDay());
        r.extraPatches.push(newPatch);
        appState.dailyRecords[today] = r;
        Store.save(`临时追加芬太尼 ${fmtMetric(newPatch.doseMg)}mg`);
        showToast(`已记录临时追加 ${fmtMetric(newPatch.doseMg)}mg（${newPatch.time}），不影响常规 72h 换贴周期`);
        renderApp();
      });
    });

    document.querySelectorAll('[data-toggle-ep-rm]').forEach((b) => b.addEventListener('click', () => {
      const [dk, pid] = b.dataset.toggleEpRm.split('|');
      if (!dk || !pid || !appState.dailyRecords[dk]) return;
      const r = normalizeRecord(JSON.parse(JSON.stringify(appState.dailyRecords[dk])));
      const ep = r.extraPatches.find((p) => p.id === pid);
      if (!ep) return;
      ep.removed = !ep.removed;
      ep.removedAt = ep.removed ? `${today} ${getNowHM()}` : '';
      appState.dailyRecords[dk] = r;
      Store.save('更新临时芬太尼贴揭除状态');
      showToast(ep.removed ? '已标记该临时贴为「已揭除」' : '已恢复为「贴敷中」');
      renderApp();
    }));

    document.querySelectorAll('[data-del-ep]').forEach((b) => b.addEventListener('click', () => {
      const [dk, pid] = b.dataset.delEp.split('|');
      if (!dk || !pid || !appState.dailyRecords[dk]) return;
      const r = normalizeRecord(JSON.parse(JSON.stringify(appState.dailyRecords[dk])));
      r.extraPatches = r.extraPatches.filter((p) => p.id !== pid);
      appState.dailyRecords[dk] = r;
      Store.save('删除临时追加芬太尼记录');
      showToast('已删除该条临时追加记录');
      renderApp();
    }));

    const btnBloodToday = document.getElementById('btnToggleBloodToday');
    if (btnBloodToday) btnBloodToday.addEventListener('click', () => {
      const r = appState.dailyRecords[today] ? { ...appState.dailyRecords[today] } : createEmptyDay();
      r.bloodTest = !r.bloodTest;
      r.bloodTime = r.bloodTest ? (r.bloodTime || getNowHM()) : '';
      appState.dailyRecords[today] = r;
      Store.save(r.bloodTest ? '打卡今日血检' : '取消今日血检');
      showToast(r.bloodTest ? '今日血检已打卡' : '已取消今日血检打卡');
      renderApp();
    });

    const toggleFollow = () => {
      appState.followUpCompleted = !appState.followUpCompleted;
      appState.followUpDate = appState.followUpCompleted ? today : '';
      Store.save(appState.followUpCompleted ? '登记完成复诊' : '撤销复诊登记');
      showToast(appState.followUpCompleted ? '已登记完成两疗程后复诊' : '已撤销复诊状态');
      renderApp();
    };
    const bft = document.getElementById('btnToggleFollowToday');
    if (bft) bft.addEventListener('click', toggleFollow);
    const bfc = document.getElementById('btnToggleFollowCard');
    if (bfc) bfc.addEventListener('click', toggleFollow);

    ['btnTodayScanLab', 'btnOpenLabSheet'].forEach((id) => {
      const el = document.getElementById(id);
      if (el) el.addEventListener('click', () => openLabScannerSheet(today));
    });

    ['btnExportIcsQuick', 'btnExportIcsBlood', 'btnExportIcsBackup'].forEach((id) => {
      const el = document.getElementById(id);
      if (el) el.addEventListener('click', exportIosCalendarIcs);
    });

    document.querySelectorAll('[data-open-day]').forEach((b) => b.addEventListener('click', () => openDayDetailSheet(b.dataset.openDay)));

    // Calendar controls
    const inC1 = document.getElementById('inputC1Start');
    if (inC1) inC1.addEventListener('change', (e) => {
      if (!isValidDateKey(e.target.value)) return;
      appState.cycle1Start = e.target.value; appState.cycle2StartCustom = '';
      Store.save(`调整第一疗程起始日为 ${e.target.value}`);
      showToast(`第一疗程已设为 ${e.target.value} 起`);
      renderApp();
    });
    const inC2 = document.getElementById('inputC2Start');
    if (inC2) inC2.addEventListener('change', (e) => {
      if (!isValidDateKey(e.target.value)) return;
      appState.cycle2StartCustom = e.target.value;
      Store.save(`调整第二疗程起始日为 ${e.target.value}`);
      showToast(`第二疗程已设为 ${e.target.value} 起`);
      renderApp();
    });
    const btnShift = document.getElementById('btnShiftC1Today');
    if (btnShift) btnShift.addEventListener('click', () => {
      appState.cycle1Start = today; appState.cycle2StartCustom = '';
      Store.save(`顺延第一疗程至今日 ${today}`);
      showToast(`已顺延第一疗程第1天至今天 (${today})`);
      renderApp();
    });
    document.querySelectorAll('[data-cycle-tab]').forEach((b) => b.addEventListener('click', () => {
      activeCycleTab = Number(b.dataset.cycleTab);
      renderApp();
    }));

    // Blood & Review controls
    document.querySelectorAll('[data-metric-chip]').forEach((b) => b.addEventListener('click', () => {
      selectedMetricName = b.dataset.metricChip;
      renderApp();
    }));
    document.querySelectorAll('[data-toggle-na-date]').forEach((b) => b.addEventListener('click', () => {
      const dk = b.dataset.toggleNaDate;
      const r = appState.dailyRecords[dk] ? { ...appState.dailyRecords[dk] } : createEmptyDay();
      const labs = [...(r.labMetrics || [])];
      const idx = labs.findIndex((m) => m.metricName === selectedMetricName);
      if (idx >= 0 && labs[idx].notApplicable) labs.splice(idx, 1);
      else {
        const sp = KNOWN_SPECS.find((s) => s.name === selectedMetricName);
        const entry = { metricName: selectedMetricName, value: null, notApplicable: true, unit: sp ? sp.unit : '', refLow: sp ? sp.lo : null, refHigh: sp ? sp.hi : null, refText: formatRefRange(sp ? sp.lo : null, sp ? sp.hi : null), refFromReport: false, flag: '' };
        if (idx >= 0) labs[idx] = entry; else labs.push(entry);
      }
      r.labMetrics = labs;
      appState.dailyRecords[dk] = normalizeRecord(r);
      Store.save(`切换 ${dk} ${selectedMetricName} 不适用`);
      renderApp();
    }));

    const inFU = document.getElementById('inputFollowUpCustom');
    if (inFU) inFU.addEventListener('change', (e) => {
      if (!isValidDateKey(e.target.value)) return;
      appState.followUpTargetCustom = e.target.value;
      Store.save(`设置复查日期为 ${e.target.value}`);
      showToast(`医院复查日已更新为 ${e.target.value}`);
      renderApp();
    });

    document.querySelectorAll('[data-checklist]').forEach((b) => b.addEventListener('click', () => {
      const set = new Set((appState.followUpChecklistCsv || '').split('|').filter(Boolean));
      const item = b.dataset.checklist;
      if (set.has(item)) set.delete(item); else set.add(item);
      appState.followUpChecklistCsv = Array.from(set).join('|');
      Store.save('更新复查准备清单');
      renderApp();
    }));

    const btnPoster = document.getElementById('btnGenPoster');
    if (btnPoster) btnPoster.addEventListener('click', openSummaryPosterDialog);

    const btnCopySum = document.getElementById('btnCopySummary');
    if (btnCopySum) btnCopySum.addEventListener('click', async () => {
      const txt = buildDoctorSummaryText();
      try { await navigator.clipboard.writeText(txt); showToast('已复制复诊摘要文本，可直接粘贴发给医生或家人'); }
      catch (_) { showToast('复制受限，请稍后重试'); }
    });

    // Backup & Sync controls
    const btnImpClip = document.getElementById('btnImportClipboard');
    if (btnImpClip) btnImpClip.addEventListener('click', async () => {
      try {
        const txt = await navigator.clipboard.readText();
        if (!txt) { showToast('剪贴板为空'); return; }
        promptImportBackup(txt);
      } catch (_) {
        showToast('请长按下方输入框「粘贴」后再点识别');
      }
    });
    const inImpFile = document.getElementById('inputImportFile');
    if (inImpFile) inImpFile.addEventListener('change', (e) => {
      const f = e.target.files[0];
      if (!f) return;
      const reader = new FileReader();
      reader.onload = () => promptImportBackup(String(reader.result || ''));
      reader.readAsText(f);
      e.target.value = '';
    });
    const btnParseBox = document.getElementById('btnParsePasteBox');
    if (btnParseBox) btnParseBox.addEventListener('click', () => {
      const v = document.getElementById('pasteImportBox').value.trim();
      if (!v) { showToast('请先粘贴备份文本'); return; }
      promptImportBackup(v);
    });

    const btnShareJson = document.getElementById('btnShareJsonBackup');
    if (btnShareJson) btnShareJson.addEventListener('click', async () => {
      const json = JSON.stringify(appState, null, 2);
      const name = `依托泊苷芬太尼打卡备份_${today}.json`;
      try {
        const file = new File([json], name, { type: 'application/json' });
        if (navigator.canShare && navigator.canShare({ files: [file] })) {
          await navigator.share({ files: [file], title: '暖程药记备份' });
          return;
        }
      } catch (_) {}
      const blob = new Blob([json], { type: 'application/json;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a'); a.href = url; a.download = name; a.click();
      setTimeout(() => URL.revokeObjectURL(url), 1500);
      showToast(`已导出 ${name}`);
    });

    const btnCopyJson = document.getElementById('btnCopyJsonBackup');
    if (btnCopyJson) btnCopyJson.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(JSON.stringify(appState));
        showToast('已复制完整备份文本，发到微信群即可与安卓手机互通');
      } catch (_) { showToast('复制失败，请使用「发微信 .json 文件」'); }
    });

    const inRemTime = document.getElementById('inputReminderTime');
    if (inRemTime) inRemTime.addEventListener('change', (e) => {
      if (!e.target.value) return;
      appState.etoposideReminderTime = e.target.value;
      Store.save(`修改服药时间为 ${e.target.value}`);
      showToast(`服药提醒时间已设为 ${e.target.value}`);
    });

    document.querySelectorAll('[data-restore-snap]').forEach((b) => b.addEventListener('click', () => {
      const target = Store.getSnapshots().find((s) => s.id === b.dataset.restoreSnap);
      if (!target) return;
      Store.save('时光机回退前留存');
      appState = normalizeState(JSON.parse(target.payload));
      Store.save(`回退至：${target.reason}`);
      showToast(`已回退到「${target.reason}」`);
      renderApp();
    }));
  }

  // =========================================================================
  // 11. Bootstrap
  // =========================================================================
  document.addEventListener('DOMContentLoaded', () => {
    initTheme();
    document.querySelectorAll('.tab-item').forEach((btn) => {
      btn.addEventListener('click', () => {
        activeTab = btn.dataset.tab;
        renderApp();
        window.scrollTo({ top: 0, behavior: 'smooth' });
      });
    });
    document.getElementById('btnHeaderScan').addEventListener('click', () => openLabScannerSheet(getTodayStr()));
    document.getElementById('btnThemeToggle').addEventListener('click', () => {
      const cur = document.documentElement.getAttribute('data-theme') === 'dark' ? 'dark' : 'light';
      const next = cur === 'dark' ? 'light' : 'dark';
      document.documentElement.setAttribute('data-theme', next);
      localStorage.setItem(STORAGE_THEME, next);
      updateThemeIcon(next);
    });
    ['daySheetBackdrop', 'labSheetBackdrop', 'dialogSheetBackdrop'].forEach((id) => {
      document.getElementById(id).addEventListener('click', (e) => {
        if (e.target.id === id) closeSheet(id);
      });
    });

    if ('serviceWorker' in navigator) {
      navigator.serviceWorker.register('./sw.js').catch(() => {});
    }

    renderApp();
  });
})();
