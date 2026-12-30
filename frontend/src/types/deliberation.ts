export type DeliberationState = 'DRAFT' | 'OPEN' | 'CONCLUDED' | 'ARCHIVED'
export interface DeliberationDetail { id:number; groupId:number; status:DeliberationState; topic:string; createdBy:number; updatedAt:string }
export type DeliberationCardState = 'loading' | 'empty' | 'error' | 'ready'
