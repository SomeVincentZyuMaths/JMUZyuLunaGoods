import { Context, Schema } from 'koishi'

export const name = 'jmu-zyu-luna-goods'
export interface Config {
  endpoint: string
  token: string
  channels: string[]
  minutes: number
}
export const Config: Schema<Config> = Schema.object({
  endpoint: Schema.string().default('http://127.0.0.1:18700').description('同机网关，仅允许回环地址'),
  token: Schema.string().role('secret').required().description('与网关进程 LUNA_BOT 相同的随机凭据'),
  channels: Schema.array(String).default([]).description('主动提醒白名单，格式为 平台:频道号。留空时不发送'),
  minutes: Schema.number().min(1).max(1440).step(1).default(10).description('检查间隔，单位为分钟')
})
interface Item {sku:string;name:string;warehouse:'MAIN'|'BOOTH';available:number;low:boolean;threshold:number}
const location = { MAIN:'总仓', BOOTH:'展位' }
const format=(rows:Item[])=>rows.map(s=>s.sku+' '+s.name+' · '+location[s.warehouse]+' 可售 '+s.available+(s.low?'（预警线 '+s.threshold+'）':'')).join('\n')

export function apply(ctx:Context, cfg:Config){
  if(!/^http:\/\/127\.0\.0\.1:\d{1,5}$/.test(cfg.endpoint) || !cfg.token.trim())throw Error('请检查本地网关和令牌')
  const url=new URL('/api/inventory/v1/stocks',cfg.endpoint)
  const channels=cfg.channels.filter(c=>/^[\w-]+:[\w.-]+$/.test(c))
  if(channels.length!==cfg.channels.length)throw Error('请检查频道配置')
  async function stocks():Promise<Item[]>{
    const res=await fetch(url,{headers:{authorization:'Bearer '+cfg.token},redirect:'error',signal:AbortSignal.timeout(5000)})
    if(!res.ok)throw Error('库存不可用')
    const rows=await res.json() as Item[]
    if(!Array.isArray(rows)||!rows.every(row=>row && typeof row.sku==='string' && typeof row.name==='string'
      && Object.hasOwn(location,row.warehouse) && Number.isInteger(row.available) && typeof row.low==='boolean'
      && Number.isInteger(row.threshold)))throw Error('库存结构异常')
    // FR-05: a partial or inconsistent snapshot must never clear the last known alarms.
    const keys=new Set(rows.map(row=>row.warehouse+'/'+row.sku))
    const catalog=['JMU-001','JMU-002','JMU-003','LUN-001','GFX-001','JMU-004']
    if(keys.size!==rows.length||rows.length!==catalog.length*2||
      rows.some(r=>!catalog.includes(r.sku)||!r.name.trim()||r.available<0||r.threshold<0||
        !Number.isSafeInteger(r.available)||!Number.isSafeInteger(r.threshold)||r.low!==(r.available<=r.threshold)))
      throw Error('库存快照不完整')
    return rows
  }
  const offline='暂时无法读取库存，请联系店员检查网关和只读凭据。'
  ctx.command('周边库存 [keyword:text]','用 SKU 或品名查询可售量',{authority:1}).action(async(_,word='')=>{
    try {
      const key=word.trim().toLowerCase()
      const rows=(await stocks()).filter(s=>(s.sku+' '+s.name).toLowerCase().includes(key))
      return format(rows)||'没有匹配的商品。'
    }catch{return offline}
  })
  ctx.command('周边预警','查询各仓低库存商品',{authority:2}).action(async()=>{
    try{return format((await stocks()).filter(s=>s.low))||'各仓库存均高于预警线。'}
    catch{return offline}
  })
  if(!channels.length)return
  let previous=new Set<string>(),busy=false,disposed=false
  ctx.on('dispose',()=>{disposed=true})
  ctx.setInterval(async()=>{
    if(disposed||busy)return
    busy=true
    try{
      const lows=(await stocks()).filter(s=>s.low)
      const key=(s:Item)=>s.warehouse+'/'+s.sku
      const fresh=lows.filter(s=>!previous.has(key(s)))
      if(disposed)return
      if(fresh.length)await ctx.broadcast(channels,'文创库存预警\n'+format(fresh))
      previous=new Set(lows.map(key))
    }catch{ctx.logger(name).warn('未完成库存预警轮询，请检查本地服务及频道权限。')}
    finally{busy=false}
  },Math.max(1,cfg.minutes)*60000)
}
