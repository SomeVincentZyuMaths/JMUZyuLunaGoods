export interface Stock {
  sku:string; name:string; category:string; warehouse:string; threshold:number
  onHand:number; reserved:number; available:number; low:boolean; value:bigint; version:number
}
export interface Line {
  sku:string; warehouse:string; documentNo:string; quantity:number; unitPrice?:number;
  channel?:string; supplier?:string; requestId?:string; expectedVersion?:number
}
export interface Order {
  command:Line; remaining:number; shipped:number; cancelled:number; time:string
}
export interface Balance {onHand:number; reserved:number; value:bigint}
export interface Movement {
  command:Line; action:string; before:Balance; after:Balance; time:string
  operator:string; cost:bigint; revenue:bigint
}
export interface Report {shipments:number; units:number; cost:bigint; revenue:bigint; profit:bigint; purchases:bigint}
export interface Settings {operator:string; warehouses:Record<string,string>}
// All accounting amounts in the UI are integer cents. The bounded unit price is a form input.
const moneyKeys=new Set(['value','cost','revenue','profit','purchases'])
export function parseResponse(text:string){
  return JSON.parse(text,(key:string,v:unknown,ctx?:{source?:string})=>{
    if(!moneyKeys.has(key)||typeof v!=='number')return v
    if(!ctx?.source && Math.abs(v)>=1e13)throw new Error('请使用支持精确金额解析的新版浏览器')
    const raw=ctx?.source??v.toFixed(2)
    const match=/^(-?)(\d+)(?:\.(\d{1,2}))?$/.exec(raw)
    if(!match)throw new Error('金额格式不正确')
    return BigInt(match[1]+match[2]+(match[3]??'').padEnd(2,'0'))
  })
}
export class ApiError extends Error {
  status:number
  constructor(status:number,message:string){super(message);this.status=status}
}
export async function api<T>(path:string,body?:Line):Promise<T>{
  const response=await fetch('/api/'+path,{
    headers:{'Content-Type':'application/json','X-Luna-Client':'console'},
    method:body?'POST':'GET',body:body?JSON.stringify(body):undefined,
    signal:AbortSignal.timeout(20000)
  })
  const result=parseResponse(await response.text())
  if(!response.ok) throw new ApiError(response.status,result.message || '操作失败，请检查服务后重试')
  return result
}
export const paths={
  INBOUND:'procurement/v1/receive',RESERVE:'sales/v1/orders',OUTBOUND:'sales/v1/ship',
  RELEASE:'sales/v1/cancel',COUNT:'inventory/v1/count',TRANSFER:'inventory/v1/transfer'
}
export type Action=keyof typeof paths
export const labels:Record<string,string>={
  INBOUND:'采购入库',RESERVE:'销售预留',OUTBOUND:'取货出库',RELEASE:'取消预留',
  COUNT:'库存盘点',TRANSFER:'调拨转出',ARRIVAL:'调拨转入'
}
export function money(v:bigint|number){
  const cents=typeof v==='bigint'?v:BigInt(Math.round(v*100))
  const abs=cents<0n?-cents:cents
  return '¥'+(cents<0n?'-':'')+(abs/100n).toLocaleString('zh-CN')+'.'+String(abs%100n).padStart(2,'0')
}
export const date=(s:string)=>new Date(s).toLocaleString('zh-CN',{month:'2-digit',day:'2-digit',hour:'2-digit',minute:'2-digit',hour12:false})
export const id=()=>crypto.randomUUID().replaceAll('-','').slice(0,12).toUpperCase()
