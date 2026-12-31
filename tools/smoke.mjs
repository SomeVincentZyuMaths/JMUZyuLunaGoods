import assert from 'node:assert/strict'
export async function smoke({url,port,bot,key,disconnect}) {
  const page=await fetch(url)
  assert.equal(page.status,200)
  const cookie=page.headers.get('set-cookie').split(';')[0]
  let checks=0
  async function api(path,body,expected=200,headers={cookie,'X-Luna-Client':'console'},host=url){
    const res=await fetch(host+'/api/'+path,{method:body?'POST':'GET',headers:{...headers,'Content-Type':'application/json'},
      body:body?JSON.stringify(body):undefined,signal:AbortSignal.timeout(15000)})
    const txt=await res.text()
    assert.equal(res.status,expected,path+' '+txt.slice(0,240))
    checks++
    return JSON.parse(txt)
  }
  const inv='inventory/v1/',sales='sales/v1/'
  const stock=()=>api(inv+'stock/JMU-001?warehouse=MAIN')
  const line={documentNo:'PO-1',sku:'JMU-001',warehouse:'MAIN',quantity:6}
  const received={...line,supplier:'鹭岛工坊',unitPrice:8}
  await api(inv+'stocks',null,401,{})
  await api(inv+'stocks',null,401,{cookie,origin:'https://foreign.invalid'})
  await api(inv+'inbound',received,401,{cookie})
  const publicRows=await api(inv+'stocks',null,200,{authorization:'Bearer '+bot})
  const botSingle=await api(inv+'stock/JMU-001',null,200,{authorization:'Bearer '+bot})
  assert.equal(publicRows.length,12)
  for(const row of [...publicRows,botSingle]){
    assert.deepEqual(Object.keys(row).sort(),['available','low','name','sku','threshold','warehouse'])
    assert.equal(row.low,row.available<=row.threshold)
  }
  for(const op of ['inbound','reserve','outbound','release'])await api(inv+op,received,403)
  await api(inv+'inbound',received,401,{authorization:'Bearer '+bot})
  await api(inv+'inbound',received,401,{'X-Luna-Key':key,'X-Service':'finance'},'http://127.0.0.1:'+(port+1))
  await api(inv+'inbound',received,401,{'X-Luna-Key':key,'X-Service':'gateway'},'http://127.0.0.1:'+(port+1))
  await api('finance/v1/summary',null,401,{authorization:'Bearer '+bot})
  await api(inv+'stocks',null,401,{},'http://127.0.0.1:'+(port+1))
  await api('finance/v1/summary',line,404)
  await api('base/v1/settings')
  await api('procurement/v1/suppliers')
  await api('procurement/v1/receive',{...received,supplier:'未注册'},400)
  await api('procurement/v1/receive',{...received,quantity:'6'},400)
  await api('procurement/v1/receive',{...received,channel:'展会现场'},400)
  assert.equal((await stock()).onHand,0)
  await api('procurement/v1/receive',received)
  await api('procurement/v1/receive',received)
  assert.equal((await stock()).available,6)
  const order={...line,documentNo:'SO-1',quantity:3}
  const reserve={...order,unitPrice:15,channel:'展会现场'}
  await api(sales+'orders',{...reserve,channel:'未开通'},400)
  await api(sales+'orders',reserve)
  await api(sales+'orders',{...reserve,quantity:2},409)
  assert.equal((await stock()).reserved,3)
  const stale=(await stock()).version
  await api(sales+'ship',{...order,quantity:2,unitPrice:-1},400)
  assert.equal((await stock()).reserved,3)
  await api(sales+'cancel',{...order,quantity:1})
  await api(sales+'ship',{...order,quantity:2})
  await api(sales+'ship',{...order,quantity:2})
  const costBefore=await api('finance/v1/cost/SO-1')
  assert.deepEqual([costBefore.revenue,costBefore.cost,costBefore.profit],[30,16,14])
  await api('procurement/v1/receive',{...received,unitPrice:20,documentNo:'PO-2'})
  const summary=await api('finance/v1/summary')
  assert.equal(summary.profit,14)
  assert.deepEqual(await api('finance/v1/cost/SO-1'),costBefore)
  await api('finance/v1/cost/PO-1',null,404)
  const orders=await api(sales+'orders')
  assert.equal(orders[0].remaining,0)
  const history=await api(inv+'ledger/SO-1')
  assert.deepEqual(history.map(r=>r.action),['OUTBOUND','RELEASE','RESERVE'])
  assert.ok(history.every(r=>r.command.documentNo==='SO-1'))
  assert.deepEqual(history[0].before,history[1].after)
  assert.deepEqual(history[1].before,history[2].after)
  await api(inv+'count',{...line,quantity:undefined,documentNo:'C-0'},400)
  const count={...line,quantity:8,documentNo:'C-1',expectedVersion:(await stock()).version}
  await api(inv+'count',{...count,quantity:undefined},400)
  await api(inv+'count',{...count,expectedVersion:undefined},400)
  await api(inv+'count',{...count,unitPrice:99},400)
  await api(inv+'count',{...count,expectedVersion:stale},409)
  assert.equal((await stock()).onHand,10)
  assert.equal((await api(inv+'ledger/C-1')).length,0)
  assert.deepEqual(await api(inv+'count',count),await api(inv+'count',count))
  await api(inv+'transfer',{...line,documentNo:'X-1'})
  assert.equal((await stock()).available,2)
  assert.equal((await api(inv+'stock/JMU-001?warehouse=BOOTH')).onHand,6)
  assert.equal((await api('base/v1/audit')).length,8)
  await api(inv+'unknown',null,404)
  const waves=Number(process.env.LUNA_LOAD || 0)
  for(let wave=1;wave<=Math.min(waves,10);wave++){
    const times=[]
    await Promise.all(Array.from({length:500},async()=>{
      const start=performance.now()
      const s=await stock()
      assert.equal(s.available,2)
      times.push(performance.now()-start)
    }))
    times.sort((a,b)=>a-b)
    console.log(JSON.stringify({wave,requests:times.length,p50:times[249],p95:times[474],max:times[499],over500:times.filter(x=>x>500).length}))
  }
  await disconnect()
  await api('finance/v1/summary',null,503)
  await api('finance/v1/cost/SO-1',null,503)
  console.log('smoke OK · requests='+checks+' (incl. load) · historical cost=16 · profit=14 · 2+6 units · offline 503')
}
