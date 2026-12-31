<script setup lang="ts">
import { computed, onMounted, ref, nextTick, watch } from 'vue'
import { LayoutDashboard, Package, ShoppingBag, ReceiptText, ChartNoAxesCombined, BookOpenText,
  RefreshCw, Plus, Search, ArrowRight, ChevronRight, X, Menu, Boxes, TriangleAlert, Check, ArrowUpRight,
  ClipboardCheck, Truck, ShoppingCart, ArrowRightLeft, ArrowDownLeft, GalleryVerticalEnd, Store } from 'lucide-vue-next'
import { api, ApiError, paths, labels, money, date, id } from './api'
import type { Stock, Order, Movement, Report, Settings, Action, Line } from './api'
import Art from './Art.vue'

const nav=[
  {name:'工作台',icon:LayoutDashboard},{name:'库存管理',icon:Package},{name:'采购入库',icon:ShoppingBag},
  {name:'销售订单',icon:ReceiptText},{name:'出入库流水',icon:BookOpenText},{name:'财务报表',icon:ChartNoAxesCombined}
]
const actions=[
 {key:'INBOUND',icon:ArrowDownLeft,title:'采购入库'},{key:'RESERVE',icon:ShoppingCart,title:'销售开单'},
 {key:'TRANSFER',icon:ArrowRightLeft,title:'仓间调拨'},{key:'COUNT',icon:ClipboardCheck,title:'库存盘点'}
] as const
const page=ref(0), sidebar=ref(false), search=ref(''), warehouse=ref(''), lowOnly=ref(false), pendingOnly=ref(false)
const stocks=ref<Stock[]>([]), orders=ref<Order[]>([]), entries=ref<Movement[]>([]), suppliers=ref<string[]>([])
const cfg=ref<Settings>({operator:'',warehouses:{}})
const report=ref<Report>(), updated=ref(''), loading=ref(false), error=ref(''), toast=ref('')
const financeError=ref(''), countValue=ref<number|''>('')
type Batch={action:'OUTBOUND'|'RELEASE';line:Line}
const pendingKey='luna:unconfirmed:v1'
function storedBatch():Batch|undefined{
  const raw=localStorage.getItem(pendingKey)
  if(!raw)return
  const saved=JSON.parse(raw) as Batch
  if(!['OUTBOUND','RELEASE'].includes(saved.action)||!saved.line?.requestId||
    !/^[A-Za-z0-9_-]{1,48}$/.test(saved.line.documentNo))throw new Error('待确认批次无效，请先核实库存流水')
  return saved
}
const unresolved=ref<Batch>(),recovering=ref(false)
function loadBatch(){
  try{unresolved.value=storedBatch();return true}
  catch{error.value='无法读取待确认批次，请核实流水并检查浏览器本地存储';return false}
}
window.addEventListener('storage',e=>{if(e.key===pendingKey)loadBatch()})
const busy=ref(false), formError=ref(''), current=ref<Action>('INBOUND')
const dialog=ref<HTMLDialogElement>(), mode=ref<'new'|'form'|'record'|'stock'>('new')
const chosen=ref<Stock>(), record=ref<Movement[]>([]), order=ref<Order>()
const form=ref<Line>({documentNo:'',sku:'',quantity:1,warehouse:'MAIN'})
const products=computed(()=>stocks.value.filter(s=>s.warehouse==='MAIN'))
const product=(sku:string)=>products.value.find(s=>s.sku===sku)?.name || sku
const alerts=computed(()=>stocks.value.filter(s=>s.low))
const match=(value:string)=>value.toLowerCase().includes(search.value.trim().toLowerCase())
const matching=(l:Line|Stock)=>!warehouse.value||l.warehouse===warehouse.value
const matches=(l:Line)=>matching(l)&&match([l.documentNo,l.sku,product(l.sku),l.supplier,l.channel].join(' '))
const visibleStock=computed(()=>stocks.value.filter(s=>matching(s)&&(!lowOnly.value||s.low)&&match(s.sku+' '+s.name+' '+s.category)))
const visibleOrders=computed(()=>orders.value.filter(o=>(!pendingOnly.value||o.remaining>0)&&matches(o.command)))
const visibleEntries=computed(()=>entries.value.filter(e=>(page.value!==2||e.action==='INBOUND')&&matches(e.command)))
const total=(key:'available'|'onHand'|'reserved')=>stocks.value.reduce((sum,s)=>sum+s[key],0)
const inventoryValue=computed(()=>stocks.value.reduce((sum,s)=>sum+s.value,0n))
const selected=computed(()=>stocks.value.find(s=>s.warehouse===form.value.warehouse&&s.sku===form.value.sku))
const wh=(value:string)=>cfg.value.warehouses[value]||value
const today=new Date().toLocaleDateString('zh-CN',{year:'numeric',month:'long',day:'numeric',weekday:'long'})
const pending=computed(()=>orders.value.filter(o=>o.remaining>0).length)
const activeOrder=computed(()=>current.value==='OUTBOUND'||current.value==='RELEASE')
const flow=(m:Movement)=>{
  const delta=m.after.onHand-m.before.onHand
  return delta? (delta>0?'+':'')+delta : m.action==='COUNT'?'±0': (m.action==='RESERVE'?'锁定 ':'释放 ')+m.command.quantity
}
async function refresh(){
  if(loading.value)return
  loading.value=true;error.value=''
  try {
    const [s,c,p,e,o]=await Promise.all([
      api<Stock[]>('inventory/v1/stocks'),api<Settings>('base/v1/settings'),api<string[]>('procurement/v1/suppliers'),
      api<Movement[]>('base/v1/audit'),api<Order[]>('sales/v1/orders')
    ])
    stocks.value=s;cfg.value=c;suppliers.value=p;entries.value=e;orders.value=o
    updated.value=new Date().toLocaleTimeString('zh-CN',{hour12:false})
  }catch(e){error.value=(e as Error).message+'。数据未更新，请刷新。'}
  finally{loading.value=false}
  loadBatch()
  void loadReport()
}
let reportSequence=0
async function loadReport(){
  const seq=++reportSequence
  report.value=undefined;financeError.value=''
  try{
    const result=await api<Report>('finance/v1/summary')
    if(seq===reportSequence)report.value=result
  }catch{
    if(seq===reportSequence)financeError.value='财务服务暂不可用，库存与订单仍可查看。请稍后刷新。'
  }
}
function go(target:number){
  page.value=target;sidebar.value=false;search.value='';warehouse.value='';lowOnly.value=false;pendingOnly.value=false
  window.scrollTo(0,0)
}
function open(m:typeof mode.value){
  formError.value='';mode.value=m
  if(!dialog.value?.open)dialog.value?.showModal()
  nextTick(()=>dialog.value?.querySelector<HTMLElement>('[data-focus]')?.focus())
}
function detail(s:Stock){chosen.value=s;open('stock')}
function showDoc(no:string){
  record.value=entries.value.filter(e=>e.command.documentNo===no)
  open('record')
}
function resumeBatch(){
  if(!loadBatch())return
  const saved=unresolved.value
  if(!saved)return
  current.value=saved.action
  form.value={...saved.line}
  order.value=orders.value.find(o=>o.command.documentNo===saved.line.documentNo)
  recovering.value=true
  open('form')
}
function create(action:Action, s?:Stock, o?:Order){
  if(o && !loadBatch())return
  if(o && unresolved.value){resumeBatch();return}
  recovering.value=false
  current.value=action;order.value=o
  const prefix={INBOUND:'PO',RESERVE:'SO',TRANSFER:'TR',COUNT:'CT',OUTBOUND:'SH',RELEASE:'CN'}[action]
  form.value={
    sku:o?.command.sku||s?.sku||products.value[0]?.sku,warehouse:o?.command.warehouse||s?.warehouse||warehouse.value||'MAIN',
    documentNo:o?.command.documentNo||prefix+'-'+id(),quantity:o?.remaining??1
  }
  if(o)form.value.requestId=id()
  if(action==='INBOUND')form.value.supplier=suppliers.value[0]
  if(action==='RESERVE')form.value.channel='校园商店'
  if(action==='COUNT'){countValue.value='';form.value.expectedVersion=selected.value?.version}
  open('form')
}
watch([()=>form.value.sku,()=>form.value.warehouse],()=>{
  if(mode.value==='form' && current.value==='COUNT'){
    countValue.value=''
    form.value.expectedVersion=selected.value?.version
  }
})
let toastTimer:number
async function submit(){
  if(busy.value||loading.value)return
  const action=current.value
  const payload={...form.value}
  if(action==='COUNT'){
    if(countValue.value===''){formError.value='请独立填写实盘数量';return}
    payload.quantity=countValue.value
  }
  busy.value=true;formError.value=''
  let sent=false
  const batch=action==='OUTBOUND'||action==='RELEASE'
  const clear=()=>{
    if(batch&&storedBatch()?.line.requestId===payload.requestId)localStorage.removeItem(pendingKey)
    loadBatch()
  }
  try{
    let recorded=false
    if(action==='OUTBOUND'||action==='RELEASE'){
      const prior=storedBatch()
      if(prior&&prior.line.requestId!==payload.requestId){resumeBatch();return}
      if(recovering.value){
        const ledger=await api<Movement[]>('inventory/v1/ledger/'+payload.documentNo)
        const previous=ledger.find(m=>m.action===action&&m.command.requestId===payload.requestId)
        if(previous){
          const c=previous.command
          if(c.sku!==payload.sku||c.warehouse!==payload.warehouse||c.quantity!==payload.quantity)
            throw new Error('原批次参数冲突，请先核查流水')
          recorded=true
        }
      }
      if(!recorded){
        localStorage.setItem(pendingKey,JSON.stringify({action,line:payload}))
        loadBatch()
      }
    }
    if(!recorded){
      sent=true
      await api<Movement>(paths[action],payload)
    }
    clear()
    dialog.value?.close()
    toast.value=(recorded?'原批次已完成，未重复扣账':labels[action]+'成功')+' · '+payload.documentNo
    clearTimeout(toastTimer);toastTimer=window.setTimeout(()=>toast.value='',5000)
    await refresh()
    if(recorded)showDoc(payload.documentNo)
  }catch(e){
    const message=(e as Error).message
    if(sent&&e instanceof ApiError&&[400,409].includes(e.status)){
      clear();recovering.value=false;formError.value=message
      if(action==='COUNT'&&e.status===409){
        countValue.value=''
        await refresh()
        form.value.expectedVersion=selected.value?.version
      }
    }else if(batch){
      recovering.value=!!unresolved.value
      formError.value=message+(recovering.value?'。请核对原批次，勿重新开单。':'。未能保存批次，请检查本地存储。')
    }else formError.value=message+'。网络异常时请保留原参数重试。'
  }finally{busy.value=false}
}
onMounted(refresh)
</script>
<template>
<div v-if="sidebar" class="mask" @click="sidebar=false"></div>
<aside :class="{expanded:sidebar}">
  <div class="logo"><img src="/moon.svg" alt="" width="39">LunaGoods</div>
  <div class="shop"><Store :size="18"/> 校园文创商店</div>
  <nav>
    <template v-for="(item,i) in nav" :key="i">
      <div v-if="i===0||i===1||i===4" class="group">{{i===0?'总览':i===1?'业务管理':'数据查询'}}</div>
      <button @click="go(i)" :class="{active:page===i}"><component :is="item.icon" :size="19"/>{{item.name}}
        <span v-if="i===3 && pending" class="badge">{{pending}}</span>
      </button>
    </template>
  </nav>
  <div class="user"><span>店</span><div>{{cfg.operator||'本地工作台'}}<small>JMUZyuLunaGoods</small></div></div>
</aside>
<main>
 <header>
   <button class="icon hamburger" aria-label="打开导航" @click="sidebar=true"><Menu/></button>
   <div><h1>{{nav[page].name}}</h1><div class="muted today">{{today}} <span v-if="updated"> · {{updated}} 更新</span></div></div>
   <div class="spacer"></div>
   <button class="icon" title="刷新数据" aria-label="刷新数据" :disabled="loading" @click="refresh"><RefreshCw :size="17" :class="{spin:loading}"/></button>
   <button class="primary" :disabled="!updated||!!error" @click="open('new')"><Plus :size="18"/>新建单据</button>
 </header>
 <div v-if="error" role="alert" class="error">{{error}}</div>
 <div v-if="unresolved&&!busy" class="error" role="status">
   {{unresolved.line.documentNo}} 有一笔{{labels[unresolved.action]}}结果待确认。
   <button class="link" @click="resumeBatch">核对原批次</button>
 </div>
 <div v-if="page===5&&!report" role="status" class="empty">{{financeError||'正在读取财务报表…'}}</div>
 <div v-if="!updated" class="empty">{{loading?'正在读取库存…':'暂无数据'}}</div>
 <template v-else>
 <section v-if="page===0" class="hero">
  <div class="hero-label"><Boxes :size="17"/> 全仓可售库存</div>
  <div class="kpi">{{total('available').toLocaleString()}}<span>件</span></div>
  <div class="figures">
    <div>在库总数 <b>{{total('onHand')}}</b></div>
    <div>已预留 <b>{{total('reserved')}}</b></div>
    <div>商品种类 <b>{{products.length}}</b></div>
  </div>
 </section>
 <div v-if="page===0" class="shortcuts">
   <button v-for="a in actions" :key="a.key" @click="create(a.key)" :disabled="!!error">
    <span :class="['tile',a.key]"><component :is="a.icon" :size="21"/></span>{{a.title}}<ChevronRight class="right" :size="16"/>
   </button>
 </div>
 <div :class="{grid:page===0}">
 <section v-if="page!==5" class="panel">
  <div class="panel-head">
    <h2>{{page<=1?'分仓库存':page===2?'到货记录':page===3?'销售订单':'库存变动'}}</h2>
    <span class="count">{{ page<=1?visibleStock.length:page===3?visibleOrders.length:visibleEntries.length}}</span>
    <div class="spacer"></div>
    <button class="link" v-if="!page" @click="go(1)">查看全部 <ArrowRight :size="15"/></button>
    <button v-if="page===2||page===3" class="link" :disabled="!!error" @click="create(page===2?'INBOUND':'RESERVE')"><Plus :size="15"/>{{page===2?'采购入库':'销售开单'}}</button>
  </div>
  <div class="tools">
    <label class="search"><Search :size="17"/><input type="search" v-model="search" :placeholder="page<=1?'搜索商品名称或 SKU':'搜索单号、商品或渠道'"></label>
    <select aria-label="筛选仓库" v-model="warehouse"><option value="">全部仓库</option><option v-for="(v,k) in cfg.warehouses" :value="k" :key="k">{{v}}</option></select>
    <label v-if="page<=1" class="toggle"><input type="checkbox" v-model="lowOnly">仅看预警</label>
    <label v-if="page===3" class="toggle"><input type="checkbox" v-model="pendingOnly">仅待取货</label>
  </div>
  <div class="scroll">
   <table v-if="page<=1">
    <thead><tr><th>商品信息</th><th>仓库</th><th>在库</th><th>预留</th><th>可售</th><th>状态</th><th v-if="page">操作</th></tr></thead>
    <tbody>
    <tr v-for="s in visibleStock" :key="s.warehouse+s.sku" @click="detail(s)">
     <td><button class="goods"><Art :sku="s.sku"/><span>{{s.name}}<small>{{s.sku}}</small></span></button></td>
     <td>{{wh(s.warehouse)}}</td><td>{{s.onHand}}</td><td>{{s.reserved}}</td><td><b :class="{warn:s.low}">{{s.available}}</b></td>
     <td><span class="pill" :class="{low:s.low}">{{s.low?'偏低':'充足'}}</span></td>
     <td v-if="page"><button class="link" @click.stop="detail(s)">管理</button></td>
    </tr>
    </tbody>
   </table>
   <table v-else-if="page===3">
    <thead><tr><th>订单号 / 时间</th><th>商品 / 仓库</th><th>渠道</th><th>单价</th><th>预订</th><th>已取</th><th>取消</th><th>待取</th><th>操作</th></tr></thead>
    <tbody><tr v-for="o in visibleOrders" :key="o.command.documentNo">
     <td><button class="link" @click="showDoc(o.command.documentNo)">{{o.command.documentNo}}</button><small>{{date(o.time)}}</small></td>
     <td>{{product(o.command.sku)}}<small>{{wh(o.command.warehouse)}}</small></td><td>{{o.command.channel}}</td>
     <td>{{money(o.command.unitPrice||0)}}</td><td>{{o.command.quantity}}</td><td>{{o.shipped}}</td><td>{{o.cancelled}}</td><td><b>{{o.remaining}}</b></td>
     <td><div class="row" v-if="o.remaining"><button class="link" @click="create('OUTBOUND',undefined,o)">取货</button>
      <button class="link" @click="create('RELEASE',undefined,o)">取消</button></div><span v-else class="pill">已结清</span></td>
    </tr></tbody>
   </table>
   <table v-else>
    <thead><tr><th>单号 / 时间</th><th>商品</th><th>仓库</th><th>{{page===2?'供应商':'类型'}}</th><th>数量变化</th><th>在库变化</th><th>成本金额</th><th>操作者</th></tr></thead>
    <tbody><tr v-for="m in visibleEntries" :key="m.time+m.action">
     <td><button class="link" @click="showDoc(m.command.documentNo)">{{m.command.documentNo}}</button><small>{{date(m.time)}}</small></td>
     <td>{{product(m.command.sku)}}</td><td>{{wh(m.command.warehouse)}}</td><td>{{page===2?m.command.supplier:labels[m.action]}}</td>
     <td>{{flow(m)}}</td><td>{{m.before.onHand}} → {{m.after.onHand}}</td><td>{{money(m.cost)}}</td><td>{{m.operator}}</td>
    </tr></tbody>
   </table>
  </div>
  <div class="empty" v-if="!(page<=1?visibleStock.length:page===3?visibleOrders.length:visibleEntries.length)">暂无匹配记录</div>
 </section>
 <div v-if="page===0" class="stack">
  <section class="panel">
    <div class="panel-head"><TriangleAlert :size="18" class="warn"/><h2>库存预警</h2><span class="count peach">{{alerts.length}}</span>
    <div class="spacer"></div><button class="link" @click="go(1);lowOnly=true">全部 <ArrowRight :size="14"/></button></div>
    <button class="alert-row" v-for="s in alerts.slice(0,3)" :key="s.sku+s.warehouse" @click="detail(s)">
     <Art :sku="s.sku"/><span>{{s.name}}<small>{{wh(s.warehouse)}} · 警戒 {{s.threshold}} 件</small></span><b class="warn right">余 {{s.available}}</b>
    </button>
    <p v-if="!alerts.length" class="empty">各仓库存均高于警戒线</p>
  </section>
  <section class="panel">
    <div class="panel-head"><h2>最近动态</h2><div class="spacer"></div><button class="link" @click="go(4)">流水 <ArrowRight :size="14"/></button></div>
    <button class="alert-row" v-for="m in entries.slice(0,4)" :key="m.time+m.action" @click="showDoc(m.command.documentNo)">
     <span :class="['tile',m.action]"><component :is="m.action==='OUTBOUND'?Truck:m.action==='INBOUND'?ArrowDownLeft:m.action==='RESERVE'?ShoppingCart:ArrowUpRight" :size="16"/></span>
     <span>{{labels[m.action]}} · {{m.command.quantity}} 件<small>{{product(m.command.sku)}}</small></span><small class="right">{{date(m.time).split(' ').pop()}}</small>
    </button>
    <p v-if="!entries.length" class="empty">录入第一笔采购后可在此查看</p>
  </section>
 </div>
 <section v-if="page===5&&report" class="panel">
  <div class="panel-head"><GalleryVerticalEnd :size="20"/><h2>已出库销售</h2><span class="muted">全部仓库 · 累计 {{report.units}} 件</span></div>
  <div class="financial"><div v-for="(n,k) in {'销售收入':report.revenue,'结转成本':report.cost,'销售毛利':report.profit,'采购金额':report.purchases,'在库货值':inventoryValue}" :key="k">{{k}}<strong>{{money(n)}}</strong></div></div>
  <p class="note">每次取货按出库时点的移动加权平均成本结转。预留、取消和调拨不计销售收入，毛利尚未扣除运营费用。</p>
  <div class="scroll"><table><thead><tr><th>单号</th><th>商品</th><th>出库时间</th><th>数量</th><th>收入</th><th>成本</th><th>毛利</th></tr></thead>
   <tbody><tr v-for="m in entries.filter(e=>e.action==='OUTBOUND')" :key="m.time"><td><button class="link" @click="showDoc(m.command.documentNo)">{{m.command.documentNo}}</button></td><td>{{product(m.command.sku)}}</td>
    <td>{{date(m.time)}}</td><td>{{m.command.quantity}}</td><td>{{money(m.revenue)}}</td><td>{{money(m.cost)}}</td><td>{{money(m.revenue-m.cost)}}</td></tr></tbody>
  </table></div>
  <div class="empty" v-if="!report.shipments">尚无已取货订单</div>
 </section>
 </div>
 </template>
</main>
<div class="toast" v-if="toast" role="status"><Check :size="18"/>{{toast}}</div>
<dialog ref="dialog" @cancel="e=>busy&&e.preventDefault()" aria-labelledby="title">
 <div class="panel-head"><h2 id="title">{{mode==='new'?'新建单据':mode==='form'?labels[current]:mode==='stock'?'库存详情':'单据流水'}}</h2>
  <div class="spacer"></div><button aria-label="关闭" class="icon" :disabled="busy" @click="dialog?.close()"><X :size="18"/></button>
 </div>
 <div v-if="mode==='new'" class="choices">
  <button v-for="a in actions" :key="a.key" @click="create(a.key)"><component :is="a.icon" :size="22"/>{{a.title}}<ChevronRight :size="16" class="right"/></button>
 </div>
 <div v-else-if="mode==='stock'&&chosen" class="detail">
   <div class="goods"><Art :sku="chosen.sku"/><div>{{chosen.name}}<small>{{chosen.sku}} · {{wh(chosen.warehouse)}}</small></div></div>
   <p>在库 {{chosen.onHand}}　已预留 {{chosen.reserved}}　可售 {{chosen.available}}</p>
   <p class="muted">库存货值 {{money(chosen.value)}}　预警线 {{chosen.threshold}} 件</p>
   <div class="choices"><button v-for="a in actions" :key="a.key" @click="create(a.key,chosen)" :disabled="!!error"><component :is="a.icon" :size="18"/>{{a.title}}</button></div>
   <button class="link" @click="go(4);search=chosen.sku;warehouse=chosen.warehouse;dialog?.close()">查看本仓流水 <ArrowRight :size="16"/></button>
 </div>
 <div v-else-if="mode==='record'" class="detail">
  <p>{{record[0]?.command.documentNo}} · {{product(record[0]?.command.sku)}}</p>
  <article v-for="m in record" :key="m.time+m.action"><b>{{labels[m.action]}}　{{wh(m.command.warehouse)}}　{{flow(m)}}</b>
   <p>在库 {{m.before.onHand}} → {{m.after.onHand}}　预留 {{m.before.reserved}} → {{m.after.reserved}}</p>
   <small>{{date(m.time)}} · {{m.operator}} · {{m.command.requestId||m.command.documentNo}}</small>
  </article>
 </div>
 <form v-else @submit.prevent="submit">
  <p v-if="recovering" class="hint">原批次 {{form.requestId}} 结果待确认。先查流水，未入账才会按原参数重试。</p>
  <label>单据编号<input required v-model.trim="form.documentNo" pattern="[A-Za-z0-9_\-]{1,48}" maxlength="48" :readonly="activeOrder"></label>
  <label>商品<select v-model="form.sku" required :disabled="activeOrder"><option v-for="s in products" :key="s.sku" :value="s.sku">{{s.name}} · {{s.sku}}</option></select></label>
  <label>{{current==='TRANSFER'?'调出仓库':'仓库'}}<select v-model="form.warehouse" required :disabled="activeOrder"><option v-for="(v,k) in cfg.warehouses" :key="k" :value="k">{{v}}</option></select></label>
  <div class="hint" v-if="selected">
   在库 {{selected.onHand}} · 可售 {{selected.available}}
   <b v-if="activeOrder"> · 本单待取 {{order?.remaining}}</b>
   <b v-if="current==='TRANSFER'"> → {{wh(form.warehouse==='MAIN'?'BOOTH':'MAIN')}}</b>
   <b v-if="current==='COUNT'"> · 至少保留 {{selected.reserved}} 件</b>
  </div>
  <label v-if="current==='INBOUND'">供应商<select v-model="form.supplier" required><option v-for="s in suppliers" :key="s">{{s}}</option></select></label>
  <label v-if="current==='RESERVE'">销售渠道<select v-model="form.channel" required><option>校园商店</option><option>展会现场</option><option>线上预订</option></select></label>
  <div class="row">
    <label v-if="current==='COUNT'">实盘总数（含预留）<input type="number" data-focus v-model.number="countValue" placeholder="请输入清点结果" required :min="selected?.reserved||0" max="1000000000" step="1"></label>
    <label v-else>数量（件）<input type="number" data-focus v-model.number="form.quantity" required min="1" :readonly="recovering||busy" :max="recovering?1000000:(order?.remaining??1000000)" step="1"></label>
    <label v-if="current==='RESERVE'||current==='INBOUND'">{{current==='RESERVE'?'销售':'进货'}}单价（元）<input type="number" v-model.number="form.unitPrice" placeholder="0.00" min="0" max="9999999.99" step="0.01" required></label>
  </div>
  <div class="error" role="alert" v-if="formError">{{formError}}</div>
  <button class="primary" :disabled="busy||loading||!!error">{{busy?'正在提交…':recovering?'核对并恢复原批次':'确认'+labels[current]}}</button>
 </form>
</dialog>
</template>
