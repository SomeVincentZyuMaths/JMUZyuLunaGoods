export interface Stock {
  sku:string; name:string; category:string; warehouse:string; threshold:number
  onHand:number; reserved:number; available:number; low:boolean; value:number
}
export interface Line {
  sku:string; warehouse:string; documentNo:string; quantity:number; unitPrice?:number;
  channel?:string; supplier?:string; requestId?:string
}
export interface Order {
  command:Line; remaining:number; shipped:number; cancelled:number; time:string
}
export interface Balance {onHand:number; reserved:number; value:number}
export interface Movement {
  command:Line; action:string; before:Balance; after:Balance; time:string
  operator:string; cost:number; revenue:number
}
export interface Report {shipments:number; units:number; cost:number; revenue:number; profit:number; purchases:number}
export interface Settings {operator:string; warehouses:Record<string,string>}
export async function api<T>(path:string,body?:Line):Promise<T>{
  const response=await fetch('/api/'+path,{
    headers:{'Content-Type':'application/json','X-Luna-Client':'console'},
    method:body?'POST':'GET',body:body?JSON.stringify(body):undefined,
    signal:AbortSignal.timeout(20000)
  })
  const result=await response.json()
  if(!response.ok) throw new Error(result.message || '操作失败，请检查服务后重试')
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
export const money=(v:number)=>'¥'+v.toLocaleString('zh-CN',{minimumFractionDigits:2,maximumFractionDigits:2})
export const date=(s:string)=>new Date(s).toLocaleString('zh-CN',{month:'2-digit',day:'2-digit',hour:'2-digit',minute:'2-digit',hour12:false})
export const id=()=>crypto.randomUUID().replaceAll('-','').slice(0,12).toUpperCase()
