const {test}=require('node:test')
const assert=require('node:assert/strict')
const {apply}=require('./lib')
const item={sku:'JMU-001',warehouse:'BOOTH',name:'南门立牌',available:2,threshold:3,low:true,value:9999}
const snapshot=()=>['JMU-001','JMU-002','JMU-003','LUN-001','GFX-001','JMU-004'].flatMap(sku=>
  ['BOOTH','MAIN'].map(warehouse=>sku===item.sku&&warehouse==='BOOTH'?{...item}:
    {sku,warehouse,name:'样品',available:15,low:false,threshold:3}))
const config={endpoint:'http://127.0.0.1:18700',token:'test-only',channels:[],minutes:5}
function fixture(t,cfg=config) {
  const cmds={},sent=[]
  const ctx={
    command(label,desc,opt){return {action(fn){cmds[label.split(' ')[0]]={fn,...opt}}}},
    on(name,cb){ctx.dispose=cb},setInterval(fn){ctx.poll=fn},
    async broadcast(channels,text){sent.push({channels,text})},logger(){return {warn(){}}}
  }
  const server={rows:snapshot(),status:200}
  t.mock.method(globalThis,'fetch',async(url,options)=>{
    assert.equal(url.href,config.endpoint+'/api/inventory/v1/stocks')
    assert.equal(options.headers.authorization,'Bearer '+config.token)
    assert.equal(options.method,undefined)
    assert.equal(options.redirect,'error')
    return Response.json(server.rows,{status:server.status})
  })
  apply(ctx,cfg)
  return {ctx,cmds,sent,server}
}
test('匹配 SKU 及中文名，不泄露成本，默认不广播',async t=>{
  const {cmds,ctx}=fixture(t)
  assert.equal(ctx.poll,undefined)
  assert.equal(cmds.周边库存.authority,1)
  assert.equal(cmds.周边预警.authority,2)
  for(const key of ['jmu-001','立牌']){
    const msg=await cmds.周边库存.fn({},key)
    assert.match(msg,/展位 可售 2/)
    assert.doesNotMatch(msg,/9999/)
  }
  assert.match(await cmds.周边库存.fn({},'不存在'),/没有匹配/)
})
test('白名单只收到新预警，恢复后可再次触发，卸载后停止',async t=>{
  const {ctx,sent,server}=fixture(t,{...config,channels:['mock:1']})
  await ctx.poll();await ctx.poll()
  assert.equal(sent.length,1);assert.deepEqual(sent[0].channels,['mock:1'])
  server.rows[0]={...item,available:5,low:false};await ctx.poll()
  server.rows=snapshot();await ctx.poll()
  assert.equal(sent.length,2)
  ctx.dispose();server.rows=[{...item,sku:'ABC'}];await ctx.poll()
  assert.equal(sent.length,2)
})
test('访问失败隐藏凭据且不产生虚假库存',async t=>{
  const {cmds,server}=fixture(t)
  server.status=401
  assert.match(await cmds.周边预警.fn(),/暂时无法/)
  server.status=200;server.rows=[{}]
  assert.match(await cmds.周边库存.fn({}),/暂时无法/)
})
test('阻止外部网关及错误频道格式',()=>{
  assert.throws(()=>apply({},{...config,endpoint:'http://example.invalid'}))
  assert.throws(()=>apply({},{...config,channels:['*']}))
})
test('不完整或矛盾快照不会解除预警或误报安全',async t=>{
  const {ctx,cmds,sent,server}=fixture(t,{...config,channels:['mock:1']})
  await ctx.poll()
  for(const rows of [[],[item],snapshot().slice(1),
    [{...item,available:-1},...snapshot().slice(1)],
    [{...item,low:false},...snapshot().slice(1)],
    [item,item,...snapshot().slice(2)]]){
    server.rows=rows
    assert.match(await cmds.周边预警.fn(),/暂时无法/)
    await ctx.poll()
  }
  server.rows=snapshot()
  await ctx.poll()
  assert.equal(sent.length,1)
  assert.match(await cmds.周边预警.fn(),/JMU-001/)
})
