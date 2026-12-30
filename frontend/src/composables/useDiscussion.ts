import { ref } from 'vue'

export interface DiscussionMessage { id:number; groupId:number; senderId:number; content:string; clientMessageId:string; createdAt:string }
export function useDiscussion() {
  const messages = ref<DiscussionMessage[]>([]), loading = ref(false), sending = ref(false), error = ref(''), draft = ref('')
  const token = () => localStorage.getItem('tripmate_token') || sessionStorage.getItem('tripmate_token') || ''
  async function load(groupId:number) { loading.value=true; error.value=''; try { const r=await fetch(`/api/v1/groups/${groupId}/discussion?page=0&size=50`,{headers:{Authorization:`Bearer ${token()}`}}); const p=await r.json(); if(!r.ok||p.code!==0) throw Error(p.message); messages.value=p.data.items } catch(e) { error.value=e instanceof Error?e.message:'加载失败' } finally { loading.value=false } }
  async function send(groupId:number) { const content=draft.value.trim(); if(!content||sending.value) return false; sending.value=true; error.value=''; const clientMessageId=crypto.randomUUID(); try { const r=await fetch(`/api/v1/groups/${groupId}/discussion`,{method:'POST',headers:{'Content-Type':'application/json',Authorization:`Bearer ${token()}`},body:JSON.stringify({clientMessageId,content})}); const p=await r.json(); if(!r.ok||p.code!==0) throw Error(p.message); messages.value.unshift(p.data); draft.value=''; return true } catch(e) { error.value=e instanceof Error?e.message:'发送失败'; return false } finally { sending.value=false } }
  return {messages,loading,sending,error,draft,load,send}
}
