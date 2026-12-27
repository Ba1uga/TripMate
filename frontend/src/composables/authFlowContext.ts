import { inject, type InjectionKey } from 'vue'
import type { useAuthFlow } from './useAuthFlow'

export type AuthFlow = ReturnType<typeof useAuthFlow>
export const authFlowKey: InjectionKey<AuthFlow> = Symbol('auth-flow')

export function useAuthFlowContext(): AuthFlow {
  const flow = inject(authFlowKey)
  if (!flow) throw new Error('认证表单必须位于 AuthPage 内')
  return flow
}
