import { computed, reactive, ref } from 'vue';
const mode = ref('login');
const loading = ref(false);
const notice = ref('');
const noticeTone = ref('error');
const showPassword = ref(false);
const loggedIn = ref(false);
const currentUser = ref(null);
const form = reactive({ username: '', password: '', nickname: '' });
const errors = reactive({ username: '', password: '', nickname: '' });
const title = computed(() => mode.value === 'login' ? '欢迎回来，旅伴' : '创建你的 TripMate');
const submitLabel = computed(() => mode.value === 'login' ? '登录 TripMate' : '注册并开始规划');
function clearNotice() { notice.value = ''; }
;
function resetErrors() { errors.username = ''; errors.password = ''; errors.nickname = ''; }
function switchMode(next) { if (loading.value || mode.value === next)
    return; mode.value = next; resetErrors(); clearNotice(); }
function validate() { resetErrors(); if (!form.username.trim())
    errors.username = '请输入用户名';
else if (form.username.trim().length > 50)
    errors.username = '用户名最多 50 个字符'; if (!form.password)
    errors.password = '请输入密码';
else if (mode.value === 'register' && form.password.length < 8)
    errors.password = '密码至少需要 8 个字符'; if (mode.value === 'register' && !form.nickname.trim())
    errors.nickname = '给自己取个昵称吧'; return !errors.username && !errors.password && !errors.nickname; }
async function submit() { clearNotice(); if (!validate())
    return; loading.value = true; try {
    const endpoint = mode.value === 'login' ? '/api/v1/auth/login' : '/api/v1/auth/register';
    const body = mode.value === 'login' ? { username: form.username.trim(), password: form.password } : { username: form.username.trim(), password: form.password, nickname: form.nickname.trim(), avatarUrl: '' };
    const response = await fetch(endpoint, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
    const payload = await response.json();
    if (!response.ok || payload.code !== 0 || !payload.data?.token)
        throw new Error(payload.message || '请求失败，请稍后再试');
    localStorage.setItem('tripmate_token', payload.data.token);
    currentUser.value = payload.data.user;
    loggedIn.value = true;
    noticeTone.value = 'success';
    notice.value = mode.value === 'login' ? '登录成功，准备好出发了吗？' : '账号创建成功，旅程从这里开始。';
}
catch (error) {
    noticeTone.value = 'error';
    notice.value = error instanceof Error ? error.message : '网络似乎有点拥挤，请稍后再试';
}
finally {
    loading.value = false;
} }
function logout() { localStorage.removeItem('tripmate_token'); loggedIn.value = false; currentUser.value = null; form.password = ''; notice.value = ''; }
debugger; /* PartiallyEnd: #3632/scriptSetup.vue */
const __VLS_ctx = {};
let __VLS_components;
let __VLS_directives;
__VLS_asFunctionalElement(__VLS_intrinsicElements.main, __VLS_intrinsicElements.main)({
    ...{ class: "auth-shell" },
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
    ...{ class: "sun-orb" },
    'aria-hidden': "true",
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
    ...{ class: "route route-one" },
    'aria-hidden': "true",
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
    ...{ class: "route route-two" },
    'aria-hidden': "true",
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.section, __VLS_intrinsicElements.section)({
    ...{ class: "intro-panel" },
    'aria-label': "TripMate 产品介绍",
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
    ...{ class: "brand-mark" },
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.span, __VLS_intrinsicElements.span)({
    ...{ class: "brand-dot" },
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
    ...{ class: "intro-copy" },
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.p, __VLS_intrinsicElements.p)({
    ...{ class: "eyebrow" },
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.h1, __VLS_intrinsicElements.h1)({});
__VLS_asFunctionalElement(__VLS_intrinsicElements.br)({});
__VLS_asFunctionalElement(__VLS_intrinsicElements.em, __VLS_intrinsicElements.em)({});
__VLS_asFunctionalElement(__VLS_intrinsicElements.p, __VLS_intrinsicElements.p)({
    ...{ class: "intro-text" },
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
    ...{ class: "trip-note" },
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.span, __VLS_intrinsicElements.span)({
    ...{ class: "note-pin" },
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({});
__VLS_asFunctionalElement(__VLS_intrinsicElements.strong, __VLS_intrinsicElements.strong)({});
__VLS_asFunctionalElement(__VLS_intrinsicElements.small, __VLS_intrinsicElements.small)({});
__VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
    ...{ class: "decor-stamp" },
    'aria-hidden': "true",
});
__VLS_asFunctionalElement(__VLS_intrinsicElements.br)({});
__VLS_asFunctionalElement(__VLS_intrinsicElements.br)({});
__VLS_asFunctionalElement(__VLS_intrinsicElements.section, __VLS_intrinsicElements.section)({
    ...{ class: "form-panel" },
    'aria-labelledby': "auth-title",
});
if (!__VLS_ctx.loggedIn) {
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
        ...{ class: "form-wrap" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
        ...{ class: "form-heading" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.p, __VLS_intrinsicElements.p)({
        ...{ class: "mobile-brand" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.span, __VLS_intrinsicElements.span)({});
    __VLS_asFunctionalElement(__VLS_intrinsicElements.h2, __VLS_intrinsicElements.h2)({
        id: "auth-title",
    });
    (__VLS_ctx.title);
    __VLS_asFunctionalElement(__VLS_intrinsicElements.p, __VLS_intrinsicElements.p)({});
    (__VLS_ctx.mode === 'login' ? '登录后继续你们的协作旅程。' : '几步完成注册，叫上朋友一起做决定。');
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
        ...{ class: "mode-tabs" },
        role: "tablist",
        'aria-label': "认证方式",
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.button, __VLS_intrinsicElements.button)({
        ...{ onClick: (...[$event]) => {
                if (!(!__VLS_ctx.loggedIn))
                    return;
                __VLS_ctx.switchMode('login');
            } },
        ...{ class: ({ active: __VLS_ctx.mode === 'login' }) },
        role: "tab",
        'aria-selected': (__VLS_ctx.mode === 'login'),
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.button, __VLS_intrinsicElements.button)({
        ...{ onClick: (...[$event]) => {
                if (!(!__VLS_ctx.loggedIn))
                    return;
                __VLS_ctx.switchMode('register');
            } },
        ...{ class: ({ active: __VLS_ctx.mode === 'register' }) },
        role: "tab",
        'aria-selected': (__VLS_ctx.mode === 'register'),
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.form, __VLS_intrinsicElements.form)({
        ...{ onSubmit: (__VLS_ctx.submit) },
        novalidate: true,
    });
    if (__VLS_ctx.mode === 'register') {
        __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
            ...{ class: "field-group" },
        });
        __VLS_asFunctionalElement(__VLS_intrinsicElements.label, __VLS_intrinsicElements.label)({
            for: "nickname",
        });
        __VLS_asFunctionalElement(__VLS_intrinsicElements.input)({
            id: "nickname",
            autocomplete: "nickname",
            placeholder: "旅途中大家怎么称呼你",
            'aria-invalid': (!!__VLS_ctx.errors.nickname),
        });
        (__VLS_ctx.form.nickname);
        if (__VLS_ctx.errors.nickname) {
            __VLS_asFunctionalElement(__VLS_intrinsicElements.span, __VLS_intrinsicElements.span)({
                ...{ class: "field-error" },
            });
            (__VLS_ctx.errors.nickname);
        }
    }
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
        ...{ class: "field-group" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.label, __VLS_intrinsicElements.label)({
        for: "username",
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.input)({
        id: "username",
        autocomplete: "username",
        placeholder: "输入你的用户名",
        'aria-invalid': (!!__VLS_ctx.errors.username),
    });
    (__VLS_ctx.form.username);
    if (__VLS_ctx.errors.username) {
        __VLS_asFunctionalElement(__VLS_intrinsicElements.span, __VLS_intrinsicElements.span)({
            ...{ class: "field-error" },
        });
        (__VLS_ctx.errors.username);
    }
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
        ...{ class: "field-group" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
        ...{ class: "label-row" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.label, __VLS_intrinsicElements.label)({
        for: "password",
    });
    if (__VLS_ctx.mode === 'register') {
        __VLS_asFunctionalElement(__VLS_intrinsicElements.span, __VLS_intrinsicElements.span)({
            ...{ class: "hint" },
        });
    }
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
        ...{ class: "password-input" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.input)({
        id: "password",
        type: (__VLS_ctx.showPassword ? 'text' : 'password'),
        autocomplete: "current-password",
        placeholder: "输入你的密码",
        'aria-invalid': (!!__VLS_ctx.errors.password),
    });
    (__VLS_ctx.form.password);
    __VLS_asFunctionalElement(__VLS_intrinsicElements.button, __VLS_intrinsicElements.button)({
        ...{ onClick: (...[$event]) => {
                if (!(!__VLS_ctx.loggedIn))
                    return;
                __VLS_ctx.showPassword = !__VLS_ctx.showPassword;
            } },
        type: "button",
        ...{ class: "eye-button" },
        'aria-label': (__VLS_ctx.showPassword ? '隐藏密码' : '显示密码'),
    });
    (__VLS_ctx.showPassword ? '隐藏' : '查看');
    if (__VLS_ctx.errors.password) {
        __VLS_asFunctionalElement(__VLS_intrinsicElements.span, __VLS_intrinsicElements.span)({
            ...{ class: "field-error" },
        });
        (__VLS_ctx.errors.password);
    }
    if (__VLS_ctx.notice) {
        __VLS_asFunctionalElement(__VLS_intrinsicElements.p, __VLS_intrinsicElements.p)({
            ...{ class: "notice" },
            ...{ class: (__VLS_ctx.noticeTone) },
            role: "alert",
        });
        (__VLS_ctx.notice);
    }
    __VLS_asFunctionalElement(__VLS_intrinsicElements.button, __VLS_intrinsicElements.button)({
        ...{ class: "submit-button" },
        type: "submit",
        disabled: (__VLS_ctx.loading),
    });
    if (__VLS_ctx.loading) {
        __VLS_asFunctionalElement(__VLS_intrinsicElements.span, __VLS_intrinsicElements.span)({
            ...{ class: "spinner" },
            'aria-hidden': "true",
        });
    }
    (__VLS_ctx.loading ? '正在连接旅程…' : __VLS_ctx.submitLabel);
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
        ...{ class: "other-way" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.span, __VLS_intrinsicElements.span)({});
    __VLS_asFunctionalElement(__VLS_intrinsicElements.button, __VLS_intrinsicElements.button)({
        type: "button",
        disabled: true,
        title: "验证码登录暂未接入",
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.small, __VLS_intrinsicElements.small)({});
    __VLS_asFunctionalElement(__VLS_intrinsicElements.p, __VLS_intrinsicElements.p)({
        ...{ class: "terms" },
    });
}
else {
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
        ...{ class: "welcome-wrap" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
        ...{ class: "welcome-icon" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.p, __VLS_intrinsicElements.p)({
        ...{ class: "eyebrow" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.h2, __VLS_intrinsicElements.h2)({});
    (__VLS_ctx.currentUser?.nickname || __VLS_ctx.currentUser?.username || '旅伴');
    __VLS_asFunctionalElement(__VLS_intrinsicElements.p, __VLS_intrinsicElements.p)({});
    (__VLS_ctx.notice);
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({
        ...{ class: "welcome-card" },
    });
    __VLS_asFunctionalElement(__VLS_intrinsicElements.span, __VLS_intrinsicElements.span)({});
    __VLS_asFunctionalElement(__VLS_intrinsicElements.div, __VLS_intrinsicElements.div)({});
    __VLS_asFunctionalElement(__VLS_intrinsicElements.strong, __VLS_intrinsicElements.strong)({});
    __VLS_asFunctionalElement(__VLS_intrinsicElements.small, __VLS_intrinsicElements.small)({});
    __VLS_asFunctionalElement(__VLS_intrinsicElements.button, __VLS_intrinsicElements.button)({
        ...{ onClick: (__VLS_ctx.logout) },
        ...{ class: "submit-button" },
        type: "button",
    });
}
/** @type {__VLS_StyleScopedClasses['auth-shell']} */ ;
/** @type {__VLS_StyleScopedClasses['sun-orb']} */ ;
/** @type {__VLS_StyleScopedClasses['route']} */ ;
/** @type {__VLS_StyleScopedClasses['route-one']} */ ;
/** @type {__VLS_StyleScopedClasses['route']} */ ;
/** @type {__VLS_StyleScopedClasses['route-two']} */ ;
/** @type {__VLS_StyleScopedClasses['intro-panel']} */ ;
/** @type {__VLS_StyleScopedClasses['brand-mark']} */ ;
/** @type {__VLS_StyleScopedClasses['brand-dot']} */ ;
/** @type {__VLS_StyleScopedClasses['intro-copy']} */ ;
/** @type {__VLS_StyleScopedClasses['eyebrow']} */ ;
/** @type {__VLS_StyleScopedClasses['intro-text']} */ ;
/** @type {__VLS_StyleScopedClasses['trip-note']} */ ;
/** @type {__VLS_StyleScopedClasses['note-pin']} */ ;
/** @type {__VLS_StyleScopedClasses['decor-stamp']} */ ;
/** @type {__VLS_StyleScopedClasses['form-panel']} */ ;
/** @type {__VLS_StyleScopedClasses['form-wrap']} */ ;
/** @type {__VLS_StyleScopedClasses['form-heading']} */ ;
/** @type {__VLS_StyleScopedClasses['mobile-brand']} */ ;
/** @type {__VLS_StyleScopedClasses['mode-tabs']} */ ;
/** @type {__VLS_StyleScopedClasses['active']} */ ;
/** @type {__VLS_StyleScopedClasses['active']} */ ;
/** @type {__VLS_StyleScopedClasses['field-group']} */ ;
/** @type {__VLS_StyleScopedClasses['field-error']} */ ;
/** @type {__VLS_StyleScopedClasses['field-group']} */ ;
/** @type {__VLS_StyleScopedClasses['field-error']} */ ;
/** @type {__VLS_StyleScopedClasses['field-group']} */ ;
/** @type {__VLS_StyleScopedClasses['label-row']} */ ;
/** @type {__VLS_StyleScopedClasses['hint']} */ ;
/** @type {__VLS_StyleScopedClasses['password-input']} */ ;
/** @type {__VLS_StyleScopedClasses['eye-button']} */ ;
/** @type {__VLS_StyleScopedClasses['field-error']} */ ;
/** @type {__VLS_StyleScopedClasses['notice']} */ ;
/** @type {__VLS_StyleScopedClasses['submit-button']} */ ;
/** @type {__VLS_StyleScopedClasses['spinner']} */ ;
/** @type {__VLS_StyleScopedClasses['other-way']} */ ;
/** @type {__VLS_StyleScopedClasses['terms']} */ ;
/** @type {__VLS_StyleScopedClasses['welcome-wrap']} */ ;
/** @type {__VLS_StyleScopedClasses['welcome-icon']} */ ;
/** @type {__VLS_StyleScopedClasses['eyebrow']} */ ;
/** @type {__VLS_StyleScopedClasses['welcome-card']} */ ;
/** @type {__VLS_StyleScopedClasses['submit-button']} */ ;
var __VLS_dollars;
const __VLS_self = (await import('vue')).defineComponent({
    setup() {
        return {
            mode: mode,
            loading: loading,
            notice: notice,
            noticeTone: noticeTone,
            showPassword: showPassword,
            loggedIn: loggedIn,
            currentUser: currentUser,
            form: form,
            errors: errors,
            title: title,
            submitLabel: submitLabel,
            switchMode: switchMode,
            submit: submit,
            logout: logout,
        };
    },
});
export default (await import('vue')).defineComponent({
    setup() {
        return {};
    },
});
; /* PartiallyEnd: #4569/main.vue */
