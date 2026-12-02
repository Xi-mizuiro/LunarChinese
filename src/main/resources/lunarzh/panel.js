(function () {
    'use strict';
    if (window.__lczhPanel) return 'already';
    window.__lczhPanel = 1;

    /*
     * LunarChinese Web UI v4
     * 全屏设置页：左侧主导航，右侧内容区；自定义文本使用独立分类栏。
     * 协议：
     *   Java -> JS  __lczhState / __lczhTextData / __lczhSysFonts / __lczhFsData / __lczhToast
     *   JS -> Java  __lczhCmd.push({k:...})
     * 性能约束：不用 backdrop-filter、不用无限动画、不在 mousemove 里做 transform。
     */

    function send(c) {
        var q = window.__lczhCmd || (window.__lczhCmd = []);
        q.push(c);
    }

    /* ============================ CSS ============================ */
    var CSS = `
*{box-sizing:border-box}
#lczh-root{position:fixed;top:0;left:0;width:0;height:0;z-index:2147483000;
  font-family:"Segoe UI","Microsoft YaHei",system-ui,sans-serif;font-size:12.5px;color:#e4e7ee;
  -webkit-font-smoothing:antialiased}
#lczh-root *{box-sizing:border-box}

#lczh-fab{position:fixed;right:20px;bottom:96px;width:40px;height:40px;border-radius:10px;
  display:flex;align-items:center;justify-content:center;cursor:pointer;user-select:none;
  font-size:15px;font-weight:600;color:#dcefff;background:#1a1f29;border:1px solid #2a3140;
  transition:background .15s,border-color .15s,color .15s}
#lczh-fab:hover{background:#232b38;border-color:#3b465a;color:#fff}

#lczh-shell{position:fixed;top:0;left:0;right:0;bottom:0;z-index:2147483002;display:none;
  background:#0a0c11;color:#e4e7ee}
#lczh-shell.on{display:flex}

#lczh-side{width:218px;flex:0 0 218px;display:flex;flex-direction:column;
  background:#0d1016;border-right:1px solid #1b2029;padding:16px 10px}
.lczh-brand{font-size:15px;font-weight:600;color:#f0f3f8;padding:0 8px 2px;letter-spacing:.2px}
.lczh-ver{font-size:10.5px;color:#6b7486;padding:0 8px 14px}
#lczh-nav{flex:1 1 auto;overflow-y:auto}
.lczh-nav-item{padding:9px 12px;border-radius:8px;font-size:12.5px;color:#8a93a6;
  cursor:pointer;user-select:none;transition:background .12s,color .12s}
.lczh-nav-item:hover{background:#151a22;color:#d6deea}
.lczh-nav-item.on{background:#16232e;color:#8fd8ff}
.lczh-side-foot{border-top:1px solid #1b2029;padding:10px 8px 0;font-size:10.5px;color:#5c6577;line-height:1.7}
.lczh-side-foot b{color:#8a93a6;font-weight:500}

#lczh-main{flex:1 1 auto;display:flex;flex-direction:column;min-width:0}
#lczh-head{flex:0 0 auto;display:flex;align-items:flex-end;gap:12px;
  padding:20px 26px 14px;border-bottom:1px solid #1b2029}
.lczh-title{font-size:19px;font-weight:600;color:#f0f3f8}
.lczh-sub{font-size:11.5px;color:#6b7486;padding-bottom:2px}
.lczh-sp{flex:1 1 auto}
.lczh-beta{font-size:10px;padding:2px 6px;border-radius:4px;color:#e0b060;
  border:1px solid #4a3a22;background:#1a1510;margin-left:8px}
.lczh-close{width:30px;height:30px;border-radius:7px;display:flex;align-items:center;justify-content:center;
  color:#8a93a6;cursor:pointer;font-size:16px;transition:background .12s,color .12s}
.lczh-close:hover{background:#1c222c;color:#fff}
#lczh-content{flex:1 1 auto;overflow-y:auto;overflow-x:hidden;padding:20px 26px 26px}
#lczh-content.text-mode{overflow:hidden;display:flex;flex-direction:column}
#lczh-content::-webkit-scrollbar{width:9px}
#lczh-content::-webkit-scrollbar-thumb{background:#2a3140;border-radius:5px}
#lczh-content::-webkit-scrollbar-track{background:transparent}
#lczh-foot{flex:0 0 auto;height:38px;display:flex;align-items:center;gap:14px;
  padding:0 26px;border-top:1px solid #1b2029;color:#5c6577;font-size:10.5px;background:#0d1016}
#lczh-foot a{color:#7f8ba3;text-decoration:none}
#lczh-foot a:hover{color:#4fc3f7}
#lczh-foot .sp{flex:1 1 auto}

.lczh-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(260px,1fr));gap:10px}
.lczh-card{background:#11151c;border:1px solid #1f2530;border-radius:10px;padding:14px}
.lczh-card-head{display:flex;align-items:baseline;gap:8px;margin-bottom:10px}
.lczh-card-head b{font-size:12.5px;font-weight:500;color:#d6deea}
.lczh-card-head span{font-size:11px;color:#657085}
.lczh-note{margin-top:14px;padding:12px 14px;border:1px solid #1b2029;border-radius:9px;
  background:#0e1117;color:#7f8ba3;font-size:11px;line-height:1.75}
.lczh-note b{color:#c9d1de;font-weight:500}
.lczh-note .err{color:#e07a7a}

.lczh-toggle{display:flex;align-items:center;gap:12px;padding:12px 14px;
  background:#11151c;border:1px solid #1f2530;border-radius:10px;cursor:pointer;user-select:none;
  transition:background .12s,border-color .12s}
.lczh-toggle:hover{background:#151a22;border-color:#2a3140}
.lczh-toggle .lbl{flex:1 1 auto;min-width:0}
.lczh-toggle .lbl b{display:block;font-size:12.5px;font-weight:500;color:#d6deea}
.lczh-toggle .lbl span{display:block;margin-top:2px;font-size:11px;color:#657085;line-height:1.4}
.lczh-sw{flex:0 0 auto;width:34px;height:18px;border-radius:9px;background:#2a3140;
  border:1px solid #333c4d;position:relative;transition:background .12s,border-color .12s}
.lczh-sw i{position:absolute;left:2px;top:2px;width:12px;height:12px;border-radius:50%;
  background:#8a93a6;transition:left .12s,background .12s}
.lczh-toggle.on .lczh-sw{background:#1d4a63;border-color:#4fc3f7}
.lczh-toggle.on .lczh-sw i{left:18px;background:#4fc3f7}

.lczh-seg{display:flex;flex-wrap:wrap;gap:5px}
.lczh-seg b{display:block;padding:6px 10px;border-radius:6px;font-size:11px;font-weight:400;
  color:#8a93a6;border:1px solid #232a36;background:#0e1117;cursor:pointer;user-select:none;
  transition:background .12s,border-color .12s,color .12s;white-space:nowrap}
.lczh-seg b:hover{color:#d6deea;border-color:#3b465a}
.lczh-seg b.on{background:#173246;border-color:#4fc3f7;color:#dff2ff}

.lczh-bar{display:flex;align-items:center;gap:7px;flex-wrap:wrap;margin-bottom:12px}
.lczh-input{height:29px;padding:0 10px;border-radius:7px;font-size:12px;color:#e4e7ee;
  background:#0e1117;border:1px solid #2a3140;outline:none;flex:1 1 180px;min-width:140px;
  transition:border-color .12s}
.lczh-input:focus{border-color:#4fc3f7}
.lczh-input::placeholder{color:#4a5263}
.lczh-meta{font-size:11px;color:#657085;flex:0 0 auto}
.lczh-btn{height:29px;padding:0 13px;border-radius:7px;display:flex;align-items:center;justify-content:center;
  font-size:11.5px;color:#c9d1de;background:#1a1f29;border:1px solid #2a3140;cursor:pointer;
  user-select:none;white-space:nowrap;transition:background .12s,border-color .12s,color .12s}
.lczh-btn:hover{background:#232b38;border-color:#3b465a;color:#fff}
.lczh-btn.pri{background:#1d4a63;border-color:#4fc3f7;color:#dff2ff}
.lczh-btn.pri:hover{background:#225a79}
.lczh-btn.sm{height:25px;padding:0 9px;font-size:11px}
.lczh-btn.off{opacity:.38;cursor:default}
.lczh-btn.off:hover{background:#1a1f29;border-color:#2a3140;color:#c9d1de}

.lczh-texts{display:flex;gap:16px;flex:1 1 auto;min-height:0;height:100%}
.lczh-cats{width:200px;flex:0 0 200px;background:#0e1117;border:1px solid #1b2029;border-radius:10px;
  padding:6px;height:100%;overflow-y:auto}
.lczh-cat{padding:8px 10px;border-radius:7px;font-size:12px;color:#8a93a6;cursor:pointer;
  user-select:none;transition:background .12s,color .12s;word-break:break-all}
.lczh-cat:hover{background:#151a22;color:#d6deea}
.lczh-cat.on{background:#16232e;color:#8fd8ff}
.lczh-text-main{flex:1 1 auto;min-width:0;display:flex;flex-direction:column;height:100%}
.lczh-text-toolbar{flex:0 0 auto;display:flex;align-items:center;gap:7px;flex-wrap:wrap;margin-bottom:10px}
.lczh-text-scroll{flex:1 1 auto;min-height:0;overflow-y:auto;border:1px solid #1b2029;
  border-radius:9px;background:#0e1117}
.lczh-thead{display:grid;grid-template-columns:1.2fr 1.2fr 70px 78px;gap:12px;
  padding:7px 12px;font-size:10.5px;color:#5c6577;border-bottom:1px solid #1b2029;
  background:#0e1117;position:sticky;top:0;z-index:1}
.lczh-trow{display:grid;grid-template-columns:1.2fr 1.2fr 70px 78px;gap:12px;align-items:center;
  padding:7px 12px;border-bottom:1px solid #1b2029;cursor:pointer;transition:background .1s}
.lczh-trow:hover{background:#151a22}
.lczh-trow .ten{font-size:12px;color:#ccd5e4;word-break:break-all;line-height:1.35}
.lczh-trow .tzh{font-size:11.5px;color:#657085;word-break:break-all;line-height:1.35}
.lczh-trow .tzh.on{color:#8fd8ff}
.lczh-trow .tact{display:flex;justify-content:flex-end}
.lczh-tag{font-size:10px;padding:1px 5px;border-radius:3px;
  border:1px solid #2a3140;color:#8a93a6;justify-self:start}
.lczh-tag.zh{border-color:#2d6b4a;color:#6fd39a}
.lczh-tag.f{color:#4fc3f7;border-color:#2b5266}
.lczh-edit{grid-column:1 / -1;display:flex;gap:6px;align-items:center;padding-top:4px}
.lczh-edit .lczh-input{height:26px;flex:1 1 200px}
.lczh-text-pager{flex:0 0 auto;display:flex;align-items:center;gap:8px;padding-top:8px}
.lczh-text-pager .lczh-meta{flex:1 1 auto;text-align:center}
.lczh-empty{padding:30px;text-align:center;color:#4a5263;font-size:12px}
.lczh-pager{display:flex;align-items:center;gap:8px;margin-top:10px}
.lczh-pager .pg{flex:1 1 auto;text-align:center;color:#657085;font-size:11px}

.lczh-kv{display:flex;gap:8px;align-items:baseline;margin-bottom:8px}
.lczh-kv .k{flex:0 0 auto;color:#5c6577;font-size:11px}
.lczh-kv .v{color:#c9d1de;font-size:12px;word-break:break-all}

#lczh-quick{position:fixed;right:20px;bottom:148px;width:256px;z-index:2147483001;
  background:#11151c;border:1px solid #222836;border-radius:10px;
  box-shadow:0 16px 48px rgba(0,0,0,.55);display:none}
#lczh-quick.on{display:block}
.lczh-qh{display:flex;align-items:center;height:34px;padding:0 12px;border-bottom:1px solid #1b2029;
  font-size:12px;font-weight:600;color:#e4e7ee}
.lczh-qb{padding:8px}
.lczh-qb .lczh-toggle{margin-bottom:5px;padding:9px 10px}
.lczh-qb .lczh-toggle .lbl b{font-size:12px}
.lczh-qb .lczh-toggle .lbl span{display:none}
.lczh-qf{padding:8px;border-top:1px solid #1b2029}
.lczh-qf .lczh-btn{width:100%}

#lczh-toast{position:fixed;left:50%;bottom:44px;transform:translateX(-50%);z-index:2147483003;
  padding:7px 14px;border-radius:7px;font-size:12px;color:#dff2ff;background:#11151c;
  border:1px solid #2a3140;box-shadow:0 8px 24px rgba(0,0,0,.5);display:none}
#lczh-toast.on{display:block}
`;

    /* ============================ 常量 ============================ */
    var YK = [-1.0, -0.5, 0.0, 0.5, 1.0, 1.5, 2.0];
    var KEYS = [['F7', 65], ['F8', 66], ['F9', 67], ['F10', 68], ['右 Ctrl', 157], ['关闭', 0]];
    var TEXT_PAGE = 50;
    var FONT_PAGE = 40;
    var FS_PAGE = 60;
    var FONT_DIR = 'C:\\Windows\\Fonts';

    var VIEW_META = {
        main: ['翻译', '控制汉化作用的范围'],
        display: ['显示', 'HUD、原生标签与英文字体'],
        tuning: ['微调', '垂直位置与打开快捷键'],
        texts: ['自定义文本', '按分类浏览、搜索并逐条修改译文'],
        font: ['字体', '替换 Lunar 界面中文使用的字体'],
        sysfonts: ['系统字体', '从已安装字体中选择'],
        fontfile: ['字体文件', '浏览磁盘上的字体文件'],
        lang: ['语言文件', '导出或重载 config/lunarzh.lang'],
        advanced: ['高级', '调试、兼容界面与恢复默认']
    };
    var NAV = [
        ['main', '翻译'], ['display', '显示'], ['tuning', '微调'],
        ['texts', '自定义文本'], ['font', '字体'], ['lang', '语言文件'], ['advanced', '高级']
    ];
    var PARENT = {
        main: null, display: null, tuning: null, texts: null,
        font: null, sysfonts: 'font', fontfile: 'font', lang: null, advanced: null
    };

    /* ============================ 状态 ============================ */
    var root, fab, quick, shell, navBox, headTitle, headSub, content, sideVer, sideSha, footInfo, toast, toastTimer;
    var view = 'main';
    var textCat = 'web', textPage = 0, textQ = '', textReq = '', textLoading = false, textTimer = null;
    var editingPath = null, lastTextData = null;
    var textPagers = [], textTotal = 0, textPages = 1;
    var sysQ = '', sysPage = 0, sysRequested = false;
    var fsDir = FONT_DIR, fsPage = 0;

    function S() {
        return window.__lczhState || {};
    }
    function el(tag, cls, text) {
        var e = document.createElement(tag);
        if (cls) e.className = cls;
        if (text != null) e.textContent = text;
        return e;
    }
    function clear(node) {
        while (node.firstChild) node.removeChild(node.firstChild);
    }
    function toastShow(msg) {
        if (!msg) return;
        if (!toast) {
            toast = el('div');
            toast.id = 'lczh-toast';
            root.appendChild(toast);
        }
        toast.textContent = msg;
        toast.classList.add('on');
        clearTimeout(toastTimer);
        toastTimer = setTimeout(function () { toast.classList.remove('on'); }, 1600);
    }
    function btn(label, cls, onClick) {
        var b = el('div', 'lczh-btn ' + (cls || ''), label);
        b.addEventListener('click', onClick);
        return b;
    }
    function input(placeholder, value, onInput) {
        var i = el('input', 'lczh-input');
        i.type = 'text';
        i.placeholder = placeholder || '';
        i.value = value || '';
        if (onInput) i.addEventListener('input', onInput);
        return i;
    }
    function note(text) {
        var n = el('div', 'lczh-note');
        n.textContent = text;
        return n;
    }

    /* ============================ 控件 ============================ */
    function switchRow(key, title, hint) {
        var row = el('div', 'lczh-toggle' + (S()[key] === true ? ' on' : ''));
        row.setAttribute('data-key', key);
        var lbl = el('div', 'lbl');
        lbl.appendChild(el('b', '', title));
        if (hint) lbl.appendChild(el('span', '', hint));
        row.appendChild(lbl);
        var sw = el('div', 'lczh-sw');
        sw.appendChild(el('i'));
        row.appendChild(sw);
        row.addEventListener('click', function () {
            var now = !row.classList.contains('on');
            row.classList.toggle('on', now);
            send({ k: 'toggle', key: key });
        });
        return row;
    }
    function segCard(key, title, hint, opts) {
        var card = el('div', 'lczh-card');
        var head = el('div', 'lczh-card-head');
        head.appendChild(el('b', '', title));
        if (hint) head.appendChild(el('span', '', hint));
        card.appendChild(head);
        var seg = el('div', 'lczh-seg');
        seg.setAttribute('data-key', key);
        opts.forEach(function (o) {
            var b = el('b', '', o[0]);
            b.setAttribute('data-v', String(o[1]));
            b.addEventListener('click', function () {
                send({ k: 'set', key: key, v: o[1] });
            });
            seg.appendChild(b);
        });
        card.appendChild(seg);
        return card;
    }

    /* ============================ 页面：翻译 / 显示 / 微调 ============================ */
    function renderMain() {
        var g = el('div', 'lczh-grid');
        g.appendChild(switchRow('enabled', '启用翻译', '关闭后恢复 Lunar 原文'));
        g.appendChild(switchRow('webI18n', '网页 UI 汉化', '主菜单、商店、发现等页面'));
        g.appendChild(switchRow('promo', '活动横幅汉化', '促销与活动倒计时文案'));
        content.appendChild(g);
        content.appendChild(note('网页相关选项重新打开页面后生效，其余即时生效。配置自动保存在 config/lunarzh.cfg。'));
    }
    function renderDisplay() {
        var g = el('div', 'lczh-grid');
        g.appendChild(switchRow('hudLabels', 'HUD 短标签', 'No target、Sprinting 等'));
        g.appendChild(switchRow('labels', '原生英文标签', '回放、暂停菜单等绘制层'));
        g.appendChild(switchRow('keepEnglish', '纯英文原字体', '英文文本保留 Lunar 原版字体'));
        content.appendChild(g);
        content.appendChild(note('原生英文标签即时生效；HUD 短标签在下一次进入游戏后生效。'));
    }
    function renderTuning() {
        var g = el('div', 'lczh-grid');
        g.appendChild(segCard('yk', '垂直偏移', '中文基线的微调值', YK.map(function (v) {
            return [v.toFixed(1), v];
        })));
        g.appendChild(segCard('openKey', '打开快捷键', 'Shift + 该键直接进入兼容界面', KEYS.map(function (k) {
            return [k[0], k[1]];
        })));
        content.appendChild(g);
        content.appendChild(note('主菜单按快捷键打开网页设置，游戏内按快捷键打开 Lunar 风格主界面；Shift + 快捷键始终进入兼容界面。'));
    }
    function renderAdvanced() {
        var g = el('div', 'lczh-grid');
        g.appendChild(switchRow('debug', '调试日志', '输出到 lunarzh-agent.log 与 latest.log'));
        g.appendChild(switchRow('compat', '改用兼容界面', '快捷键直接打开原 MC 风格界面'));
        var card = el('div', 'lczh-card');
        var head = el('div', 'lczh-card-head');
        head.appendChild(el('b', '', '恢复默认'));
        head.appendChild(el('span', '', '所有开关与选项'));
        card.appendChild(head);
        card.appendChild(btn('恢复默认值', 'pri', function () {
            send({ k: 'toggle', key: 'reset' });
            toastShow('已恢复默认');
        }));
        g.appendChild(card);
        content.appendChild(g);
        var s = S();
        var info = el('div', 'lczh-note');
        info.appendChild(el('div', '', '语言表 ' + (s.langCount == null ? '-' : s.langCount) + ' 条 · 文件覆盖 '
            + (s.langFileCount == null ? '-' : s.langFileCount) + ' 条 · 网页 UI ' + (s.webCount == null ? '-' : s.webCount) + ' 条'));
        info.appendChild(el('div', '', '自定义译文保存在 config/lunarzh-tr.json；完整语料库在 config/lunarzh.lang。'));
        content.appendChild(info);
    }

    /* ============================ 页面：自定义文本 ============================ */
    function textCatName() {
        var cats = S().cats || [];
        for (var i = 0; i < cats.length; i++) {
            if (cats[i].k === textCat) return cats[i].n;
        }
        return textCat;
    }
    function requestTexts(force) {
        var key = textCat + '|' + textPage + '|' + textQ;
        if (!force && textReq === key) return;
        textReq = key;
        textLoading = true;
        send({ k: 'fetch', what: 'texts', cat: textCat, page: textPage, size: TEXT_PAGE, q: textQ });
    }
    function renderTexts() {
        var cats = S().cats || [{ k: 'web', n: '网页 UI' }];
        textPagers = [];
        var wrap = el('div', 'lczh-texts');
        var rail = el('div', 'lczh-cats');
        cats.forEach(function (c) {
            var item = el('div', 'lczh-cat' + (c.k === textCat ? ' on' : ''), c.n);
            item.addEventListener('click', function () {
                if (textCat === c.k) return;
                textCat = c.k;
                textPage = 0;
                textQ = '';
                editingPath = null;
                lastTextData = null;
                textLoading = true;
                textReq = '';
                render();
            });
            rail.appendChild(item);
        });
        wrap.appendChild(rail);

        var main = el('div', 'lczh-text-main');
        var bar = el('div', 'lczh-text-toolbar');
        var search = input('搜索原文 / 译文 / 键名', textQ, function () {
            var v = this.value;
            clearTimeout(textTimer);
            textTimer = setTimeout(function () {
                textQ = v;
                textPage = 0;
                editingPath = null;
                lastTextData = null;
                textLoading = true;
                textReq = '';
                requestTexts(true);
                renderTextList();
            }, 250);
        });
        search.style.flex = '0 1 320px';
        search.style.maxWidth = '380px';
        bar.appendChild(search);
        bar.appendChild(el('div', 'lczh-meta', textCatName()));
        bar.appendChild(makePager());
        bar.appendChild(btn('刷新', 'sm', function () {
            lastTextData = null;
            textLoading = true;
            textReq = '';
            requestTexts(true);
            renderTextList();
        }));
        main.appendChild(bar);

        var scroll = el('div', 'lczh-text-scroll');
        scroll.id = 'lczh-text-scroll';
        main.appendChild(scroll);
        main.appendChild(makePager());
        wrap.appendChild(main);
        content.appendChild(wrap);

        if (!lastTextData || lastTextData.cat !== textCat) requestTexts(false);
        renderTextList();
    }
    function makePager() {
        var box = el('div', 'lczh-text-pager');
        var prev = btn('上一页', 'sm', function () { goTextPage(-1); });
        var info = el('div', 'lczh-meta', '');
        var next = btn('下一页', 'sm', function () { goTextPage(1); });
        box.appendChild(prev);
        box.appendChild(info);
        box.appendChild(next);
        textPagers.push({ prev: prev, info: info, next: next });
        return box;
    }
    function goTextPage(delta) {
        if (delta < 0 && textPage <= 0) return;
        if (delta > 0 && textPage >= textPages - 1) return;
        textPage += delta;
        editingPath = null;
        lastTextData = null;
        textLoading = true;
        textReq = '';
        requestTexts(true);
        renderTextList();
    }
    function updateTextPagers() {
        for (var i = 0; i < textPagers.length; i++) {
            var p = textPagers[i];
            p.info.textContent = '第 ' + (textPage + 1) + ' / ' + textPages + ' 页 · 共 ' + textTotal + ' 条';
            p.prev.classList.toggle('off', textPage <= 0);
            p.next.classList.toggle('off', textPage >= textPages - 1);
        }
    }
    function renderTextList() {
        var box = document.getElementById('lczh-text-scroll');
        if (!box) return;
        clear(box);
        var d = window.__lczhTextData;
        var match = d && d.cat === textCat && d.page === textPage && (d.q || '') === textQ;
        if (!match) {
            if (!textLoading) requestTexts(false);
            box.appendChild(el('div', 'lczh-empty', '正在加载...'));
            return;
        }
        if (d !== lastTextData) {
            lastTextData = d;
            textLoading = false;
        }
        textTotal = d.total == null ? (d.items || []).length : d.total;
        textPages = Math.max(1, Math.ceil(textTotal / TEXT_PAGE));
        updateTextPagers();

        var thead = el('div', 'lczh-thead');
        thead.appendChild(el('div', '', '英文原文'));
        thead.appendChild(el('div', '', '中文译文'));
        thead.appendChild(el('div', '', '状态'));
        thead.appendChild(el('div', '', '操作'));
        box.appendChild(thead);

        var frag = document.createDocumentFragment();
        (d.items || []).forEach(function (it) {
            frag.appendChild(textRow(it));
        });
        box.appendChild(frag);
        if (!textTotal) box.appendChild(el('div', 'lczh-empty', '该分类没有匹配的条目'));
    }
    function textRow(it) {
        var row = el('div', 'lczh-trow');
        var primary = it.e || '';
        var path = it.p || '';
        if (!primary && path.indexOf('web|') === 0) primary = path.substring(4);
        if (!primary && path.indexOf('web::') === 0) primary = path.substring(5);
        row.appendChild(el('div', 'ten', primary || path));
        var hasZh = it.o || it.f;
        row.appendChild(el('div', 'tzh' + (hasZh ? ' on' : ''), it.z || '使用默认译文'));

        if (it.r) {
            row.appendChild(el('div', 'lczh-tag', '参考'));
        } else if (it.f) {
            row.appendChild(el('div', 'lczh-tag f', '文件'));
        } else if (it.o) {
            row.appendChild(el('div', 'lczh-tag zh', '自定'));
        } else {
            row.appendChild(el('div', 'lczh-tag', '默认'));
        }

        var act = el('div', 'tact');
        if (!it.r && editingPath !== it.p) {
            var edit = btn('编辑', 'sm', function (e) {
                if (e && e.stopPropagation) e.stopPropagation();
                editingPath = it.p;
                renderTextList();
            });
            act.appendChild(edit);
            row.addEventListener('click', function () {
                editingPath = it.p;
                renderTextList();
            });
        }
        row.appendChild(act);

        if (!it.r && editingPath === it.p) {
            var editor = el('div', 'lczh-edit');
            var inp = input('', it.o ? (it.z || '') : '', null);
            var save = btn('保存', 'pri sm', function () {
                send({ k: 'text', p: it.p, v: inp.value, cat: textCat, page: textPage, size: TEXT_PAGE, q: textQ });
                editingPath = null;
                lastTextData = null;
                textLoading = true;
                textReq = '';
                toastShow('已保存，正在刷新');
                renderTextList();
            });
            var cancel = btn('取消', 'sm', function () {
                editingPath = null;
                renderTextList();
            });
            editor.appendChild(inp);
            editor.appendChild(save);
            editor.appendChild(cancel);
            if (it.o) {
                var restore = btn('还原', 'sm', function () {
                    send({ k: 'text', p: it.p, v: '', cat: textCat, page: textPage, size: TEXT_PAGE, q: textQ });
                    editingPath = null;
                    lastTextData = null;
                    textLoading = true;
                    textReq = '';
                    toastShow('已还原');
                    renderTextList();
                });
                editor.appendChild(restore);
            }
            row.appendChild(editor);
            setTimeout(function () { inp.focus(); }, 0);
            inp.addEventListener('keydown', function (e) {
                if (e.key === 'Enter') save.click();
                else if (e.key === 'Escape') cancel.click();
            });
        }
        return row;
    }

    /* ============================ 页面：字体 ============================ */
    function renderFont() {
        var s = S();
        var mode = s.fontMode == null ? 0 : s.fontMode;
        var g = el('div', 'lczh-grid');
        var opts = [
            ['Minecraft 默认', '不替换网页字体', 0],
            ['系统字体', '从已安装字体中选择', 1],
            ['字体文件', '浏览 .ttf / .otf / .ttc', 2]
        ];
        opts.forEach(function (o) {
            var card = el('div', 'lczh-toggle' + (mode === o[2] ? ' on' : ''));
            var lbl = el('div', 'lbl');
            lbl.appendChild(el('b', '', o[0]));
            lbl.appendChild(el('span', '', o[1]));
            card.appendChild(lbl);
            if (mode === o[2]) card.appendChild(el('div', 'lczh-tag zh', '当前'));
            card.addEventListener('click', function () {
                if (o[2] === 0) {
                    send({ k: 'font', mode: 0, v: '' });
                    toastShow('已恢复默认字体');
                    render();
                } else if (o[2] === 1) {
                    sysRequested = false;
                    setView('sysfonts');
                } else {
                    fsPage = 0;
                    setView('fontfile');
                }
            });
            g.appendChild(card);
        });
        content.appendChild(g);
        var info = el('div', 'lczh-note');
        info.appendChild(el('div', '', '当前：' + (mode === 0 ? 'Minecraft 默认字体' : (s.fontStatus || s.fontValue || '未选择'))));
        if (s.fontError) info.appendChild(el('div', 'err', s.fontError));
        info.appendChild(el('div', '', '字体只影响 Lunar 界面里的中文；建议选择带中文字形的字体，否则会出现方框。'));
        content.appendChild(info);
    }
    function renderSysFonts() {
        if (!window.__lczhSysFonts && !sysRequested) {
            sysRequested = true;
            send({ k: 'fs', act: 'sys' });
        }
        var bar = el('div', 'lczh-bar');
        bar.appendChild(input('搜索字体名', sysQ, function () {
            var v = this.value;
            clearTimeout(textTimer);
            textTimer = setTimeout(function () { sysQ = v; sysPage = 0; render(); }, 180);
        }));
        bar.appendChild(btn('返回', 'sm', function () { setView('font'); }));
        content.appendChild(bar);

        var all = window.__lczhSysFonts;
        if (!all) {
            content.appendChild(el('div', 'lczh-empty', '正在读取系统字体...'));
            return;
        }
        var names = [];
        for (var i = 0; i < all.length; i++) {
            var n = typeof all[i] === 'string' ? all[i] : all[i].n;
            if (n && (!sysQ || n.toLowerCase().indexOf(sysQ.toLowerCase()) >= 0)) names.push(n);
        }
        var maxPage = Math.max(1, Math.ceil(names.length / FONT_PAGE));
        if (sysPage >= maxPage) sysPage = maxPage - 1;
        var from = sysPage * FONT_PAGE;
        var to = Math.min(names.length, from + FONT_PAGE);
        content.appendChild(el('div', 'lczh-meta', '共 ' + names.length + ' 个字体'));

        var list = el('div', 'lczh-list');
        list.style.marginTop = '8px';
        var frag = document.createDocumentFragment();
        var cur = S().fontValue;
        for (var k = from; k < to; k++) {
            (function (name) {
                var row = el('div', 'lczh-trow');
                var main = el('div', 'tmain');
                main.appendChild(el('div', 'ten', name));
                row.appendChild(main);
                if (name === cur) row.appendChild(el('div', 'lczh-tag zh', '当前'));
                row.addEventListener('click', function () {
                    send({ k: 'font', mode: 1, v: name });
                    toastShow('已应用 ' + name);
                    setView('font');
                });
                frag.appendChild(row);
            })(names[k]);
        }
        list.appendChild(frag);
        content.appendChild(list);
        if (!names.length) content.appendChild(el('div', 'lczh-empty', '没有匹配的字体'));

        var pager = el('div', 'lczh-pager');
        var prev = btn('上一页', 'sm', function () { if (sysPage > 0) { sysPage--; render(); } });
        if (sysPage <= 0) prev.classList.add('off');
        var next = btn('下一页', 'sm', function () { if (sysPage < maxPage - 1) { sysPage++; render(); } });
        if (sysPage >= maxPage - 1) next.classList.add('off');
        pager.appendChild(prev);
        pager.appendChild(el('div', 'pg', '第 ' + (sysPage + 1) + ' / ' + maxPage + ' 页'));
        pager.appendChild(next);
        content.appendChild(pager);
    }
    function renderFontFile() {
        if (!window.__lczhFsData || window.__lczhFsData.dir !== fsDir) {
            send({ k: 'fs', act: 'list', dir: fsDir });
        }
        var bar = el('div', 'lczh-bar');
        bar.appendChild(btn('上一级', 'sm', function () {
            var d = window.__lczhFsData;
            if (d && d.parent) { fsDir = d.parent; fsPage = 0; render(); }
        }));
        bar.appendChild(btn('字体目录', 'sm', function () { fsDir = FONT_DIR; fsPage = 0; render(); }));
        bar.appendChild(btn('返回', 'sm', function () { setView('font'); }));
        content.appendChild(bar);

        var data = window.__lczhFsData;
        if (!data || data.dir !== fsDir) {
            content.appendChild(el('div', 'lczh-empty', '正在读取目录...'));
            return;
        }
        var kv = el('div', 'lczh-kv');
        kv.appendChild(el('div', 'k', '路径'));
        kv.appendChild(el('div', 'v', data.dir));
        content.appendChild(kv);

        var items = data.items || [];
        var maxPage = Math.max(1, Math.ceil(items.length / FS_PAGE));
        if (fsPage >= maxPage) fsPage = maxPage - 1;
        var from = fsPage * FS_PAGE;
        var to = Math.min(items.length, from + FS_PAGE);
        var list = el('div', 'lczh-list');
        var frag = document.createDocumentFragment();
        for (var k = from; k < to; k++) {
            (function (f) {
                var row = el('div', 'lczh-trow');
                var main = el('div', 'tmain');
                main.appendChild(el('div', 'ten', f.n));
                row.appendChild(main);
                row.appendChild(el('div', 'lczh-tag', f.d ? '目录' : '字体'));
                row.addEventListener('click', function () {
                    if (f.d) {
                        fsDir = joinPath(data.dir, f.n);
                        fsPage = 0;
                        render();
                    } else {
                        send({ k: 'fs', act: 'pick', path: joinPath(data.dir, f.n) });
                        toastShow('已应用 ' + f.n);
                        setView('font');
                    }
                });
                frag.appendChild(row);
            })(items[k]);
        }
        list.appendChild(frag);
        content.appendChild(list);
        if (!items.length) content.appendChild(el('div', 'lczh-empty', '该目录没有字体文件'));

        var pager = el('div', 'lczh-pager');
        var prev = btn('上一页', 'sm', function () { if (fsPage > 0) { fsPage--; render(); } });
        if (fsPage <= 0) prev.classList.add('off');
        var next = btn('下一页', 'sm', function () { if (fsPage < maxPage - 1) { fsPage++; render(); } });
        if (fsPage >= maxPage - 1) next.classList.add('off');
        pager.appendChild(prev);
        pager.appendChild(el('div', 'pg', '第 ' + (fsPage + 1) + ' / ' + maxPage + ' 页 · ' + items.length + ' 项'));
        pager.appendChild(next);
        content.appendChild(pager);
    }
    function joinPath(dir, name) {
        return dir.endsWith('\\') ? dir + name : dir + '\\' + name;
    }

    /* ============================ 页面：语言文件 ============================ */
    function renderLang() {
        var s = S();
        var g = el('div', 'lczh-grid');
        var exp = el('div', 'lczh-card');
        exp.appendChild(el('b', '', '导出 / 重新导出'));
        exp.appendChild(el('div', 'lczh-meta', '写入 config/lunarzh.lang，旧文件备份为 .bak'));
        exp.appendChild(btn('导出语料库', 'pri', function () { send({ k: 'lang', act: 'export' }); }));
        g.appendChild(exp);
        var rel = el('div', 'lczh-card');
        rel.appendChild(el('b', '', '重新加载'));
        rel.appendChild(el('div', 'lczh-meta', '修改 lunarzh.lang 后立即生效'));
        rel.appendChild(btn('重新加载', '', function () { send({ k: 'lang', act: 'reload' }); }));
        g.appendChild(rel);
        var stat = el('div', 'lczh-card');
        stat.appendChild(el('b', '', '统计'));
        stat.appendChild(el('div', 'lczh-meta', '语言表 ' + (s.langCount == null ? '-' : s.langCount)
            + ' 条 · 文件覆盖 ' + (s.langFileCount == null ? '-' : s.langFileCount) + ' 条'));
        stat.appendChild(btn('刷新统计', '', function () { send({ k: 'lang', act: 'count' }); }));
        g.appendChild(stat);
        content.appendChild(g);

        var info = el('div', 'lczh-note');
        info.appendChild(el('div', '', '文件：config/lunarzh.lang'));
        info.appendChild(el('div', '', '格式：语言表 key=中文，网页 UI 写作 web|English=中文；# 开头为注释。'));
        info.appendChild(el('div', '', '只应用与内置译文不同的行；网页 UI 共 ' + (s.webCount == null ? '-' : s.webCount) + ' 条。'));
        content.appendChild(info);
    }

    /* ============================ 路由 ============================ */
    var RENDER = {
        main: renderMain, display: renderDisplay, tuning: renderTuning,
        texts: renderTexts, font: renderFont, sysfonts: renderSysFonts,
        fontfile: renderFontFile, lang: renderLang, advanced: renderAdvanced
    };
    function navKey(v) {
        return (v === 'sysfonts' || v === 'fontfile') ? 'font' : v;
    }
    function setView(v) {
        view = v;
        if (v !== 'texts') editingPath = null;
        updateNav();
        render();
    }
    function render() {
        if (!content) return;
        clear(content);
        content.classList.toggle('text-mode', view === 'texts');
        var meta = VIEW_META[view] || ['设置', ''];
        headTitle.textContent = meta[0];
        headSub.textContent = meta[1];
        RENDER[view]();
        content.scrollTop = 0;
    }
    function updateNav() {
        if (!navBox) return;
        var active = navKey(view);
        var items = navBox.querySelectorAll('.lczh-nav-item');
        for (var i = 0; i < items.length; i++) {
            items[i].classList.toggle('on', items[i].getAttribute('data-view') === active);
        }
    }

    /* ============================ 状态同步 ============================ */
    function applyState() {
        var s = S();
        if (sideVer) sideVer.textContent = 'v' + (s.version || '3.1.2');
        if (sideSha) sideSha.textContent = s.sha ? ('SHA-256 ' + s.sha) : '';
        if (footInfo) footInfo.textContent = '配置自动保存在 config/lunarzh.cfg · Shift+F7 兼容界面';

        var toggles = root.querySelectorAll('.lczh-toggle[data-key]');
        for (var i = 0; i < toggles.length; i++) {
            var k = toggles[i].getAttribute('data-key');
            if (typeof s[k] === 'boolean') toggles[i].classList.toggle('on', s[k]);
        }
        var segs = root.querySelectorAll('.lczh-seg[data-key]');
        for (var j = 0; j < segs.length; j++) {
            var key = segs[j].getAttribute('data-key');
            var cur = Number(s[key]);
            var bs = segs[j].children;
            for (var n = 0; n < bs.length; n++) {
                var bv = Number(bs[n].getAttribute('data-v'));
                bs[n].classList.toggle('on', Math.abs(bv - cur) < 0.001);
            }
        }
        if (view === 'texts') {
            var d = window.__lczhTextData;
            if (d && d.cat === textCat && d.page === textPage && (d.q || '') === textQ && d !== lastTextData) {
                lastTextData = d;
                textLoading = false;
                renderTextList();
            }
        }
        if (view === 'sysfonts' && window.__lczhSysFonts && content.querySelector('.lczh-empty')) {
            render();
        }
        if (view === 'fontfile' && window.__lczhFsData && window.__lczhFsData.dir === fsDir
            && content.querySelector('.lczh-empty')) {
            render();
        }
        if (window.__lczhToast) {
            toastShow(window.__lczhToast);
            window.__lczhToast = null;
        }
    }

    /* ============================ 组装 ============================ */
    function build() {
        root = el('div');
        root.id = 'lczh-root';
        var st = el('style');
        st.textContent = CSS;
        root.appendChild(st);

        fab = el('div', '', '汉');
        fab.id = 'lczh-fab';
        fab.title = 'LunarChinese 设置';
        // Web 设置暂时下线：不显示悬浮入口，只能从原版设置里的 Beta 按钮打开
        fab.style.display = 'none';
        root.appendChild(fab);

        shell = el('div');
        shell.id = 'lczh-shell';

        var side = el('div');
        side.id = 'lczh-side';
        side.appendChild(el('div', 'lczh-brand', 'LunarChinese'));
        sideVer = el('div', 'lczh-ver', 'v' + (S().version || '3.1.2'));
        side.appendChild(sideVer);
        navBox = el('div');
        navBox.id = 'lczh-nav';
        NAV.forEach(function (p) {
            var item = el('div', 'lczh-nav-item', p[1]);
            item.setAttribute('data-view', p[0]);
            if (p[0] === 'main') item.classList.add('on');
            item.addEventListener('click', function () { setView(p[0]); });
            navBox.appendChild(item);
        });
        side.appendChild(navBox);
        var sf = el('div', 'lczh-side-foot');
        sideSha = el('div', '', '');
        sf.appendChild(sideSha);
        sf.appendChild(el('div', '', '作者 Trusler / Xi_mizuiro'));
        side.appendChild(sf);
        shell.appendChild(side);

        var main = el('div');
        main.id = 'lczh-main';
        var head = el('div');
        head.id = 'lczh-head';
        var titles = el('div');
        headTitle = el('div', 'lczh-title', '翻译');
        headSub = el('div', 'lczh-sub', '控制汉化作用的范围');
        titles.appendChild(headTitle);
        titles.appendChild(headSub);
        head.appendChild(titles);
        head.appendChild(el('div', 'lczh-beta', 'Beta 不稳定'));
        head.appendChild(el('div', 'lczh-sp'));
        var x = el('div', 'lczh-close', '\u2715');
        x.addEventListener('click', closeShell);
        head.appendChild(x);
        main.appendChild(head);

        content = el('div');
        content.id = 'lczh-content';
        main.appendChild(content);

        var foot = el('div');
        foot.id = 'lczh-foot';
        [['仓库', 'repo'], ['Trusler', 'a1'], ['Xi_mizuiro', 'a2']].forEach(function (p) {
            var a = el('a', '', p[0]);
            a.href = 'javascript:void 0';
            a.addEventListener('click', function (e) {
                e.preventDefault();
                send({ k: 'open', gui: p[1] });
            });
            foot.appendChild(a);
        });
        foot.appendChild(el('div', 'sp'));
        footInfo = el('span', '', '');
        foot.appendChild(footInfo);
        main.appendChild(foot);
        shell.appendChild(main);
        root.appendChild(shell);

        quick = el('div');
        quick.id = 'lczh-quick';
        quick.appendChild(el('div', 'lczh-qh', '快捷设置'));
        var qb = el('div', 'lczh-qb');
        qb.appendChild(switchRow('enabled', '启用翻译', ''));
        qb.appendChild(switchRow('webI18n', '网页 UI 汉化', ''));
        qb.appendChild(switchRow('hudLabels', 'HUD 短标签', ''));
        qb.appendChild(switchRow('debug', '调试日志', ''));
        quick.appendChild(qb);
        var qf = el('div', 'lczh-qf');
        qf.appendChild(btn('打开完整设置', 'pri', function () { openShell(); }));
        quick.appendChild(qf);
        root.appendChild(quick);

        document.body.appendChild(root);
        fab.addEventListener('click', function () {
            if (quick.classList.contains('on')) closeQuick();
            else openQuick();
        });
        updateNav();
        render();
        window.__lczhOpen = openShell;
        window.__lczhApplyState = applyState;
        applyState();
    }
    function openQuick() { quick.classList.add('on'); }
    function closeQuick() { quick.classList.remove('on'); }
    function openShell() {
        closeQuick();
        shell.classList.add('on');
        setView('main');
    }
    function closeShell() {
        shell.classList.remove('on');
        editingPath = null;
    }

    document.addEventListener('keydown', function (e) {
        if (e.key !== 'Escape') return;
        if (shell && shell.classList.contains('on')) {
            if (view !== 'main' && !editingPath) setView(PARENT[view] || 'main');
            else closeShell();
        } else if (quick && quick.classList.contains('on')) {
            closeQuick();
        }
    });

    function guard() {
        if (!document.body) return;
        if (!document.getElementById('lczh-root')) document.body.appendChild(root);
    }
    function boot() {
        if (!document.body) {
            setTimeout(boot, 200);
            return;
        }
        build();
        setInterval(guard, 1500);
    }
    boot();
    return 'ok';
})();
