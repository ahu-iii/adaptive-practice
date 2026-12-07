/**
 * 作答页：一次显示一题、答题卡、倒计时、自动保存、交卷。
 * 自动保存（spec §4）：每 30 秒、切换题目时、页面被切到后台或关闭时，把改动过的题 POST 到 /student/practices/save。
 * 服务器只在作答中且没过截止时间时接受；返回 409（已交卷、已截止）就锁定页面，不再重试。
 * 交卷：先把没保存的改动存完，再 POST 到 /student/practices/submit，成功后跳到成绩页。
 * 截止后没交卷的由服务器定时任务自动交卷；页面每 30 秒刷新一次，收卷后作答页会被重定向到成绩页。
 * 刷新不丢显示：浏览器在新页面已经从服务器取回之后才触发旧页面的 pagehide，那时发出的保存一定晚于新页面的渲染，
 * 新页面会显示保存前的答案。所以离开页面时把还没确认保存成功的答案暂存进 sessionStorage，新页面加载后恢复到表单上再保存一次。
 */
(() => {
    const root = document.getElementById('answer');
    if (!root) {
        return;
    }
    const AUTOSAVE_MS = 30000;
    const URGENT_SECONDS = 300;
    /** 截止后多久刷新一次：定时任务每分钟收一次卷，收完后服务器会把作答页重定向到成绩页。 */
    const RECHECK_MS = 30000;
    const practiceId = Number(root.dataset.practiceId);
    const saveUrl = root.dataset.saveUrl;
    const submitUrl = root.dataset.submitUrl;
    /** 暂存的 key 带作答记录 id：同一个标签页里换账号登录，也不会把别人的答案恢复到自己的答卷上。 */
    const pendingKey = 'answer-pending-' + root.dataset.submissionId;
    let editable = root.dataset.editable === 'true';

    const items = [...root.querySelectorAll('.answer-paper > li')];
    const sheetLinks = [...root.querySelectorAll('.sheet-item')];
    const statusEl = document.getElementById('save-status');
    const saveNow = document.getElementById('save-now');
    const submitBtn = document.getElementById('submit-paper');
    const submitBtns = [...root.querySelectorAll('#submit-paper, [data-submit-paper]')];
    const jumpBtn = document.getElementById('jump-unanswered');
    const answeredEl = document.getElementById('answered-count');

    /** 改动过、还没保存成功的题目 id。 */
    const dirty = new Set();
    /** 正在保存、还没收到结果的题目 id。 */
    let inflight = [];
    let saving = null;
    let current = 0;

    // ---------- 一次显示一题 ----------

    root.classList.add('is-paged');
    items.forEach((li) => li.querySelector('.answer-nav').hidden = false);

    function indexFromHash() {
        const i = items.findIndex((li) => '#' + li.id === location.hash);
        return i < 0 ? 0 : i;
    }

    function show(index, focus) {
        if (index < 0 || index >= items.length) {
            return;
        }
        if (index !== current && dirty.size > 0) {
            save();
        }
        current = index;
        items.forEach((li, i) => li.hidden = i !== index);
        sheetLinks.forEach((a, i) => {
            a.classList.toggle('is-current', i === index);
            if (i === index) {
                a.setAttribute('aria-current', 'step');
            } else {
                a.removeAttribute('aria-current');
            }
        });
        history.replaceState(null, '', '#' + items[index].id);
        if (focus) {
            // 换题后把焦点放到题干上，读屏能读出新题；页面滚回试题顶部
            const stem = items[index].querySelector('.stem');
            stem.tabIndex = -1;
            stem.focus({preventScroll: true});
            root.scrollIntoView({block: 'start', behavior: 'smooth'});
        }
    }

    root.addEventListener('click', (e) => {
        const go = e.target.closest('[data-go]');
        if (go) {
            show(current + (go.dataset.go === 'next' ? 1 : -1), true);
            return;
        }
        const link = e.target.closest('.sheet-item');
        if (link) {
            e.preventDefault();
            show(sheetLinks.indexOf(link), true);
            return;
        }
        const sub = e.target.closest('[data-submit-paper]');
        if (sub) {
            submitPaper(sub);
        }
    });

    if (jumpBtn) {
        jumpBtn.addEventListener('click', () => {
            const after = sheetLinks.findIndex((a, i) => i > current && !a.classList.contains('is-answered'));
            const idx = after >= 0 ? after : sheetLinks.findIndex((a) => !a.classList.contains('is-answered'));
            if (idx >= 0) {
                show(idx, true);
            }
        });
    }

    // ---------- 读取答案 ----------

    function liOf(qid) {
        return root.querySelector(`.answer-paper > li[data-qid="${qid}"]`);
    }

    function valueOf(li) {
        const name = 'q' + li.dataset.qid;
        const fields = [...li.querySelectorAll(`[name="${name}"]`)];
        switch (li.dataset.type) {
            case 'SINGLE':
            case 'JUDGE': {
                const checked = fields.find((f) => f.checked);
                return checked ? checked.value : null;
            }
            case 'MULTIPLE':
                return fields.filter((f) => f.checked).map((f) => f.value);
            case 'BLANK':
                return fields.map((f) => f.value);
            default:
                return fields[0].value;
        }
    }

    /** valueOf 的反向：把一个答案填回表单。 */
    function setValue(li, value) {
        const fields = [...li.querySelectorAll(`[name="q${li.dataset.qid}"]`)];
        switch (li.dataset.type) {
            case 'SINGLE':
            case 'JUDGE':
                fields.forEach((f) => f.checked = f.value === value);
                break;
            case 'MULTIPLE':
                fields.forEach((f) => f.checked = (value || []).includes(f.value));
                break;
            case 'BLANK':
                fields.forEach((f, i) => f.value = (value || [])[i] ?? '');
                break;
            default:
                fields[0].value = value ?? '';
                window.refreshCharCount?.(fields[0]);
        }
    }

    function isAnswered(value) {
        if (Array.isArray(value)) {
            return value.some((v) => v.trim() !== '');
        }
        return value !== null && value.trim() !== '';
    }

    function syncJump() {
        if (!jumpBtn) {
            return;
        }
        const answered = sheetLinks.filter((a) => a.classList.contains('is-answered')).length;
        jumpBtn.hidden = !editable || answered === 0 || answered === sheetLinks.length;
    }

    function refreshAnswered(li) {
        const link = sheetLinks[items.indexOf(li)];
        const answered = isAnswered(valueOf(li));
        link.classList.toggle('is-answered', answered);
        link.setAttribute('aria-label', link.getAttribute('aria-label').replace(/(已答|未答)$/, answered ? '已答' : '未答'));
        answeredEl.textContent = sheetLinks.filter((a) => a.classList.contains('is-answered')).length;
        syncJump();
    }

    function onEdit(e) {
        const li = e.target.closest('.answer-paper > li');
        if (!li || !editable) {
            return;
        }
        dirty.add(li.dataset.qid);
        refreshAnswered(li);
        setStatus('有未保存的修改');
    }

    root.addEventListener('input', onEdit);
    root.addEventListener('change', onEdit);
    syncJump();

    // ---------- 自动保存 ----------

    function setStatus(text, error) {
        statusEl.textContent = text;
        statusEl.classList.toggle('is-error', !!error);
    }

    function lock(message) {
        editable = false;
        dirty.clear();
        dropPending();
        root.querySelectorAll('.answer-paper input, .answer-paper textarea').forEach((f) => f.disabled = true);
        [saveNow, jumpBtn, ...submitBtns].forEach((b) => b && (b.disabled = true));
        syncJump();
        setStatus(message);
    }

    /**
     * 保存改动过的题。同一时间只发一个请求；请求期间又有改动，结束后接着保存。
     * keepalive：页面关闭时请求也能发完。
     */
    function save(keepalive) {
        if (!editable || dirty.size === 0) {
            return saving || Promise.resolve();
        }
        if (saving) {
            return saving.then(() => save(keepalive));
        }
        const ids = [...dirty];
        dirty.clear();
        inflight = ids;
        const answers = {};
        ids.forEach((id) => answers[id] = valueOf(liOf(id)));
        setStatus('正在保存…');
        saving = api(saveUrl, {
            method: 'POST',
            keepalive: !!keepalive,
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({id: practiceId, answers}),
        }).then((data) => {
            setStatus(dirty.size > 0 ? '有未保存的修改' : `已保存 · ${data.savedAt}`);
        }).catch((err) => {
            if (err.code === 409) {
                lock(err.message);
                return;
            }
            // 网络断了或服务器出错：放回待保存，下一轮再试
            ids.forEach((id) => dirty.add(id));
            setStatus(`保存失败：${err.message}，将自动重试`, true);
        }).finally(() => {
            saving = null;
            inflight = [];
        });
        return saving;
    }

    if (saveNow) {
        saveNow.addEventListener('click', () => {
            if (dirty.size === 0 && !saving) {
                setStatus('答案均已保存');
                return;
            }
            save();
        });
    }
    setInterval(() => save(), AUTOSAVE_MS);

    // ---------- 刷新、离开页面时暂存没确认保存的答案 ----------

    /** 存储不可用（隐私模式、被禁用）时什么都不做，只靠离开页面时的 keepalive 保存。 */
    function dropPending() {
        try {
            sessionStorage.removeItem(pendingKey);
        } catch (e) {
            // 忽略
        }
    }

    /** 没保存的加上正在保存的，都按表单上的当前值暂存；没有就清掉，旧的暂存不会留到下次。 */
    function keepPending() {
        const ids = new Set([...dirty, ...inflight]);
        if (!editable || ids.size === 0) {
            dropPending();
            return;
        }
        const answers = {};
        ids.forEach((id) => answers[id] = valueOf(liOf(id)));
        try {
            sessionStorage.setItem(pendingKey, JSON.stringify(answers));
        } catch (e) {
            // 忽略
        }
    }

    /** 页面加载时：有暂存就填回表单、标记为改动过，马上保存一次。已截止、已锁定的直接丢掉。 */
    function restorePending() {
        let answers = null;
        try {
            answers = JSON.parse(sessionStorage.getItem(pendingKey) || 'null');
        } catch (e) {
            answers = null;
        }
        dropPending();
        if (!answers || !editable) {
            return;
        }
        Object.entries(answers).forEach(([qid, value]) => {
            const li = liOf(qid);
            if (li) {
                setValue(li, value);
                dirty.add(qid);
                refreshAnswered(li);
            }
        });
        if (dirty.size > 0) {
            setStatus('正在保存…');
            save();
        }
    }

    function leave() {
        keepPending();
        save(true);
    }

    document.addEventListener('visibilitychange', () => {
        if (document.visibilityState === 'hidden') {
            leave();
        }
    });
    window.addEventListener('pagehide', leave);
    restorePending();

    // ---------- 交卷 ----------

    function setSubmitting(on) {
        submitBtns.forEach((b) => {
            b.classList.toggle('is-busy', on);
            b.toggleAttribute('aria-busy', on);
            b.disabled = on || !editable;
        });
    }

    /**
     * 交卷前先 await save()：最后几秒的改动还在 dirty 里，不先存完就会丢。
     * 保存失败（dirty 还有内容）就不交卷，让学生检查网络后再点；保存时收到 409 说明已经交过或已截止，页面已锁定。
     */
    async function submitPaper(trigger) {
        const activeBtn = trigger || submitBtn;
        if (!editable || !activeBtn || activeBtn.disabled) {
            return;
        }
        const left = sheetLinks.length - sheetLinks.filter((a) => a.classList.contains('is-answered')).length;
        const message = left > 0
            ? `尚有 ${left} 题未作答，未作答的题按 0 分计。交卷后不可修改，确定交卷？`
            : '交卷后不可修改答案，确定交卷？';
        if (!await confirmDialog(message, '交卷')) {
            activeBtn.focus();
            return;
        }
        setSubmitting(true);
        await save();
        if (!editable) {
            setSubmitting(false);
            return;
        }
        if (dirty.size > 0) {
            setSubmitting(false);
            setStatus('答案尚未保存，暂不能交卷。请检查网络后重试', true);
            return;
        }
        setStatus('正在交卷…');
        try {
            const data = await api(submitUrl, {
                method: 'POST',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify({id: practiceId}),
            });
            lock('已交卷，正在跳转到成绩页…');
            location.href = data.redirect;
        } catch (err) {
            if (err.code === 409) {
                // 已经交过（另一个标签页、自动交卷）或已截止：锁定页面，重新打开作答页，由服务器决定去成绩页还是显示截止提示
                lock(err.message);
                setTimeout(() => location.replace(location.pathname + location.search), 1500);
                return;
            }
            setSubmitting(false);
            setStatus(`交卷失败：${err.message}，请稍后重试`, true);
        }
    }

    if (submitBtn) {
        submitBtn.addEventListener('click', () => submitPaper(submitBtn));
    }

    // ---------- 倒计时 ----------

    const countdown = document.getElementById('countdown');
    const countdownValue = document.getElementById('countdown-value');
    const deadline = Date.now() + Number(root.dataset.remaining) * 1000;

    function pad(n) {
        return String(n).padStart(2, '0');
    }

    function tick() {
        const left = Math.max(0, Math.round((deadline - Date.now()) / 1000));
        const days = Math.floor(left / 86400);
        const hms = `${pad(Math.floor(left % 86400 / 3600))}:${pad(Math.floor(left % 3600 / 60))}:${pad(left % 60)}`;
        countdownValue.textContent = days > 0 ? `${days} 天 ${hms}` : hms;
        countdown.classList.toggle('is-urgent', left > 0 && left <= URGENT_SECONDS);
        if (left === 15) {
            // 快到截止时间，把最后的改动先存下来，不等 30 秒那一轮
            save();
        }
        if (left === 0) {
            countdown.classList.add('is-over');
            countdownValue.textContent = '已截止';
            const message = '已到截止时间，答案已锁定。系统将在一分钟内自动交卷，随后跳转到成绩页';
            if (editable) {
                save().then(() => lock(message));
            } else {
                setStatus(message);
            }
            setTimeout(() => location.reload(), RECHECK_MS);
            return false;
        }
        return true;
    }

    if (tick()) {
        const timer = setInterval(() => tick() || clearInterval(timer), 1000);
    }

    show(indexFromHash(), false);
})();
