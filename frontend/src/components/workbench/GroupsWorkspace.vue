<script setup lang="ts">
import { onMounted } from 'vue'
import { displayCity, displayDate, displayRole, useGroups } from '../../composables/useGroups'
import type { GroupSummary } from '../../types/group'

const emit = defineEmits<{ toast: [message: string] }>()
const { groups, loading, error, detail, detailLoading, detailError, name, targetCity, travelDate, submitting, createError, canSubmit, load, openDetail, create, closeDetail } = useGroups()

async function onCreate() {
  const created = await create()
  if (created) {
    emit('toast', '活动已发起')
    await openDetail(created.id)
  }
}

onMounted(() => { void load() })
</script>

<template>
  <section class="groups-workspace" aria-label="发起活动">
    <!-- 活动详情 -->
    <template v-if="detailLoading">
      <section class="workbench-state"><span class="loading-orbit" />正在打开活动详情…</section>
    </template>
    <template v-else-if="detailError">
      <section class="workbench-state workbench-state--error"><strong>{{ detailError }}</strong><button class="secondary-button" type="button" @click="closeDetail">返回活动列表</button></section>
    </template>
    <template v-else-if="detail">
      <article class="group-detail workbench-panel">
        <button class="group-back" type="button" @click="closeDetail">‹ 返回活动列表</button>
        <div class="group-detail__head">
          <div>
            <div class="eyebrow">YOUR NEXT JOURNEY</div>
            <h2>{{ detail.name }}</h2>
          </div>
          <span class="status-pill">{{ detail.status === 'DISSOLVED' ? '已解散' : '进行中' }}</span>
        </div>
        <div class="group-detail__facts">
          <div><span>活动地点</span><strong>{{ displayCity(detail.targetCity) }}</strong></div>
          <div><span>出行日期</span><strong>{{ displayDate(detail.travelDate) }}</strong></div>
          <div><span>同行人数</span><strong>{{ detail.members.length }} 人</strong></div>
        </div>
        <div class="group-detail__section">
          <h3>同行者</h3>
          <div class="group-member" v-for="member in detail.members" :key="member.userId">
            <span class="avatar">{{ (member.nickname || member.username || '?')[0] }}</span>
            <div><strong>{{ member.nickname || member.username }}</strong><span>@{{ member.username }}</span></div>
            <b>{{ displayRole(member.role) }}</b>
          </div>
        </div>
      </article>
    </template>

    <!-- 列表 + 创建表单 -->
    <template v-else>
      <article class="groups-create workbench-panel">
        <div class="panel-heading">
          <div><h3>发起一场新活动</h3><p>先把活动名字定下来，城市和日期可以之后再和同行者商量。</p></div>
        </div>
        <form class="groups-form" @submit.prevent="onCreate">
          <label class="groups-field">
            <span>活动名称 <i aria-hidden="true">*</i></span>
            <input v-model="name" type="text" maxlength="100" placeholder="例如：苏州慢游 · 周末两日" aria-label="活动名称" />
          </label>
          <div class="groups-form__row">
            <label class="groups-field">
              <span>目标城市</span>
              <input v-model="targetCity" type="text" maxlength="100" placeholder="待商定" aria-label="目标城市" />
            </label>
            <label class="groups-field">
              <span>出行日期</span>
              <input v-model="travelDate" type="date" aria-label="出行日期" />
            </label>
          </div>
          <p v-if="createError" class="groups-error" role="alert">{{ createError }}</p>
          <button class="primary-button" type="submit" :disabled="!canSubmit">{{ submitting ? '发起中…' : '发起活动' }}</button>
        </form>
      </article>

      <section class="groups-list" aria-label="我发起的活动">
        <div class="panel-heading"><div><h3>我发起的活动</h3><p>城市或日期还没定的活动，会先显示「待商定」。</p></div></div>
        <section v-if="loading" class="workbench-state"><span class="loading-orbit" />正在加载活动…</section>
        <section v-else-if="error" class="workbench-state workbench-state--error"><strong>{{ error }}</strong><button class="secondary-button" type="button" @click="load">重新加载</button></section>
        <p v-else-if="!groups.length" class="groups-empty">还没有发起过活动。填好上面的表单，发出第一场一起出发的邀请吧。</p>
        <button v-for="group in groups" :key="group.id" type="button" class="group-card" @click="openDetail(group.id)">
          <span class="group-card__mark">{{ group.name[0] }}</span>
          <span class="group-card__copy"><strong>{{ group.name }}</strong><small>{{ displayCity(group.targetCity) }} · {{ displayDate(group.travelDate) }}</small></span>
          <span class="group-card__meta"><b>{{ group.memberCount }} 人</b><small>{{ group.role === 'OWNER' ? '我发起的' : '我参与的' }}</small></span>
        </button>
      </section>
    </template>
  </section>
</template>

<style scoped>
.groups-workspace {
  display: grid;
  gap: 20px;
}

.groups-create {
  padding: 26px;
}

.groups-form {
  display: grid;
  gap: 16px;
  margin-top: 18px;
}

.groups-form__row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}

.groups-field {
  display: grid;
  gap: 7px;
}

.groups-field span {
  color: var(--wb-muted);
  font-size: 11px;
}

.groups-field span i {
  color: var(--wb-orange);
  font-style: normal;
}

.groups-field input {
  width: 100%;
  min-width: 0;
  border: 1px solid var(--wb-line);
  border-radius: 14px;
  background: oklch(100% 0 0);
  padding: 12px 14px;
  font-family: inherit;
  font-size: 14px;
  color: var(--wb-ink);
  outline: none;
  transition: border-color .18s ease;
}

.groups-field input:focus {
  border-color: var(--wb-orange);
}

.groups-form .primary-button {
  justify-self: start;
  min-width: 140px;
}

.groups-form .primary-button:disabled {
  opacity: .55;
  cursor: not-allowed;
  transform: none;
}

.groups-error {
  margin: 0;
  color: oklch(52% .16 28);
  font-size: 12px;
}

.groups-list {
  display: grid;
  gap: 14px;
}

.groups-list .workbench-state {
  min-height: 160px;
}

.groups-empty {
  margin: 0;
  padding: 26px;
  color: var(--wb-muted);
  font-size: 13px;
  text-align: center;
  border: 1px dashed var(--wb-line);
  border-radius: var(--wb-radius);
}

.group-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
  border: 1px solid var(--wb-line);
  border-radius: var(--wb-radius);
  background: oklch(100% 0 0 / .62);
  text-align: left;
  cursor: pointer;
  transition: transform .18s ease, border-color .18s ease;
}

.group-card:hover {
  transform: translateY(-1px);
  border-color: oklch(80% .08 55);
}

.group-card__mark {
  width: 40px;
  height: 40px;
  flex: 0 0 auto;
  border-radius: 14px;
  display: grid;
  place-items: center;
  background: var(--wb-orange-soft);
  color: oklch(45% .1 42);
  font-size: 15px;
  font-weight: 800;
}

.group-card__copy {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.group-card__copy strong {
  font-size: 14px;
}

.group-card__copy small {
  color: var(--wb-muted);
  font-size: 11px;
}

.group-card__meta {
  margin-left: auto;
  display: grid;
  gap: 4px;
  justify-items: end;
}

.group-card__meta b {
  font-size: 13px;
}

.group-card__meta small {
  color: var(--wb-muted);
  font-size: 10px;
}

.group-detail {
  padding: 26px;
}

.group-back {
  border: 0;
  background: transparent;
  color: var(--wb-muted);
  font-size: 12px;
  cursor: pointer;
  padding: 0;
  margin-bottom: 16px;
}

.group-detail__head {
  display: flex;
  justify-content: space-between;
  align-items: start;
  gap: 20px;
}

.group-detail__head h2 {
  margin: 0;
  font-family: "Manrope", "Noto Sans SC", sans-serif;
  font-size: 30px;
  letter-spacing: -.035em;
}

.group-detail__facts {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 20px;
  padding: 22px 0;
  margin-top: 8px;
  border-bottom: 1px solid var(--wb-line);
}

.group-detail__facts div {
  display: grid;
  gap: 6px;
}

.group-detail__facts span {
  color: var(--wb-muted);
  font-size: 11px;
}

.group-detail__facts strong {
  font-size: 14px;
}

.group-detail__section {
  margin-top: 20px;
}

.group-detail__section h3 {
  margin: 0 0 12px;
  font-size: 15px;
}

.group-member {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 12px 0;
  border-top: 1px solid var(--wb-line);
}

.group-member > div {
  display: grid;
  gap: 3px;
  min-width: 0;
}

.group-member strong {
  font-size: 12px;
}

.group-member span:not(.avatar) {
  color: var(--wb-muted);
  font-size: 11px;
}

.group-member > b {
  margin-left: auto;
  padding: 5px 9px;
  border-radius: 999px;
  background: var(--wb-orange-soft);
  color: oklch(45% .1 42);
  font-size: 10px;
}

@media (max-width: 680px) {
  .groups-form__row {
    grid-template-columns: 1fr;
  }
  .group-detail__facts {
    grid-template-columns: 1fr;
  }
}
</style>
