/**
 * 题目表单：
 * - 按题型显示对应的答案区（选项 / 对错 / 填空 / 参考答案），隐藏区的输入框禁用，不随表单提交；
 * - 单选时“正确答案”是单选按钮，多选时是复选框；
 * - 新建题目时，知识点下拉框只显示所选课程的知识点。
 */
(() => {
    const form = document.getElementById('question-form');
    if (!form) {
        return;
    }
    const typeSelect = form.elements.type;
    const courseSelect = form.querySelector('select[name="courseId"]');
    const kpSelect = form.elements.kpId;

    function syncType() {
        const type = typeSelect.value;
        form.querySelectorAll('[data-types]').forEach((section) => {
            const show = section.dataset.types.split(' ').includes(type);
            section.hidden = !show;
            section.querySelectorAll('input, textarea, select').forEach((input) => {
                input.disabled = !show;
            });
        });
        const multiple = type === 'MULTIPLE';
        const keys = [...form.querySelectorAll('input[name="answerKey"]')];
        if (!multiple) {
            // 从多选切回单选时只保留第一个勾选。要在改 type 之前取消其余的：
            // 同名单选按钮里后一个被选中时，浏览器会把前一个取消掉，结果一个都不剩
            keys.filter((input) => input.checked).slice(1).forEach((input) => {
                input.checked = false;
            });
        }
        keys.forEach((input) => {
            input.type = multiple ? 'checkbox' : 'radio';
        });
        const hint = form.querySelector('[data-answer-hint]');
        if (hint) {
            hint.textContent = multiple ? '勾选所有正确选项（至少两个）。' : '勾选唯一的正确选项。';
        }
        const stemHint = form.querySelector('[data-stem-hint]');
        if (stemHint) {
            stemHint.textContent = type === 'BLANK'
                ? '用 ____ 表示填空位置；支持代码块（```）与 LaTeX 公式（$...$）。'
                : '支持代码块（```）与 LaTeX 公式（$...$）。';
        }
    }

    function syncCourse() {
        if (!courseSelect) {
            return;
        }
        const courseId = courseSelect.value;
        for (const option of kpSelect.options) {
            if (!option.value) {
                continue;
            }
            const match = option.dataset.course === courseId;
            option.hidden = !match;
            option.disabled = !match;
        }
        if (kpSelect.selectedOptions[0] && kpSelect.selectedOptions[0].disabled) {
            kpSelect.value = '';
        }
    }

    typeSelect.addEventListener('change', syncType);
    if (courseSelect) {
        courseSelect.addEventListener('change', syncCourse);
    }
    syncType();
    syncCourse();
})();
