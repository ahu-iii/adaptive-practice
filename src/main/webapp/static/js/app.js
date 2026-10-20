/**
 * 统一的 AJAX 封装：带上 X-Requested-With，让 ExceptionFilter / AuthFilter 返回 JSON；
 * 后端约定响应体为 {code, msg, data}，code 为 0 表示成功。
 */
async function api(url, options = {}) {
    const resp = await fetch(url, {
        ...options,
        headers: {'X-Requested-With': 'XMLHttpRequest', ...(options.headers || {})},
    });
    if (resp.status === 401) {
        // 重新加载会被 AuthFilter 重定向到登录页
        location.reload();
        throw new Error('登录已过期');
    }
    const body = await resp.json();
    if (body.code !== 0) {
        throw new Error(body.msg || '请求失败');
    }
    return body.data;
}
