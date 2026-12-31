import { spawn, spawnSync } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { fileURLToPath, pathToFileURL } from 'node:url'
import { dirname, join, resolve } from 'node:path'
import { existsSync, mkdirSync, cpSync, mkdtempSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { createServer } from 'node:net'
import { setTimeout as delay } from 'node:timers/promises'
import { smoke } from './smoke.mjs'

const root = dirname(dirname(fileURLToPath(import.meta.url)))
process.chdir(root)
const win=process.platform==='win32'
const tempRoot=win && /[\\/]windowstemp$/i.test(tmpdir())?dirname(tmpdir()):tmpdir()
const workspace=resolve(process.env.LUNA_BUILD || join(tempRoot,'codex','JMUZyuLunaGoods','build'))
if(/[;"\r\n]/.test(workspace))throw Error('请使用不含分号或引号的构建目录')
const src=join(root,'07-代码')
const action=process.argv[2]||'start'
const port=Number(process.env.LUNA_BASE || (action==='test'?18720:18700))
const roles=['gateway','inventory','procurement','sales','finance','base']
const children=[]
// A recipient can verify a peer only for the specific directed link.
const outbound=Object.fromEntries(roles.map(role=>[role,{}]))
const trust=Object.fromEntries(roles.map(role=>[role,{}]))
for (const to of roles.slice(1)) {
  for(const from of (to==='inventory'?roles.filter(r=>r!=='inventory'):['gateway'])){
    trust[to][from]=outbound[from][to]=randomBytes(32).toString('hex')
  }
}
const encode=map=>Object.entries(map).map(([role,k])=>role+':'+k).join(',')
const bot=process.env.LUNA_BOT || randomBytes(26).toString('hex')
if(!Number.isInteger(port)||port<1024||port>65530)throw Error('LUNA_BASE 超出范围')
mkdirSync(workspace,{recursive:true})
process.env.LUNA_BUILD=workspace
process.env.TMPDIR=process.env.TEMP=process.env.TMP=workspace
const jdk=process.env.JAVA_HOME
if(jdk) process.env.PATH = join(jdk,'bin')+(win?';':':')+process.env.PATH
function run(cmd,args,cwd=root) {
  // Fixed commands and flags only. The workspace travels through the environment.
  const p=win?spawnSync(process.env.ComSpec||'cmd.exe',['/d','/c',[cmd,...args].join(' ')],
    {cwd,stdio:'inherit',windowsHide:true}):spawnSync(cmd,args,{cwd,stdio:'inherit'})
  if(p.error||p.status!==0) throw p.error || Error(cmd+' 执行失败，退出码 '+p.status)
}
function nodePackage(name,task) {
  const dest=join(workspace,name)
  cpSync(join(src,name),dest,{recursive:true,filter:p=>!/[\\/](node_modules|dist|lib)([\\/]|$)/.test(p)})
  run('npm',['ci','--no-audit','--no-fund','--ignore-scripts'],dest)
  run('npm',['run',task],dest)
}
function build(){
  run('mvn',['-B','-ntp','-f','07-代码/pom.xml','-Pluna-workspace','clean','package'])
  nodePackage('web','build')
  nodePackage('koishi','test')
}
async function checkPort(p){
  await new Promise((res,rej)=>{
    const server=createServer().once('error',()=>rej(Error('端口 '+p+' 被占用，请设置 LUNA_BASE 或先关闭上一实例')))
    server.listen(p,'127.0.0.1',()=>server.close(res))
  })
}
let stopping=false
function stop(){stopping=true;for(const child of children)if(child.exitCode===null)child.kill()}
process.on('exit',stop)
process.on('SIGINT',()=>{stop();process.exitCode=130})
process.on('SIGTERM',()=>{stop();process.exitCode=143})
const url='http://127.0.0.1:'+port
async function serve(){
  await Promise.all(roles.map((r,i)=>checkPort(port+i)))
  const db=['test','browser'].includes(action)?join(mkdtempSync(join(workspace,'integration-')),'test'):resolve(process.env.LUNA_DB || join(root,'runtime','luna'))
  const demo=action!=='test'&&process.env.LUNA_DEMO!=='false'
  const jar=join(workspace,'java','luna.jar')
  if(!existsSync(jar))throw Error('未找到构建产物，请先执行 node tools/luna.mjs build')
  for(const [i,role] of roles.entries()){
    const localEnv=Object.fromEntries(Object.entries(process.env).filter(([name])=>
      /^(PATH|SYSTEMROOT|WINDIR|HOME|USERPROFILE|TMP|TEMP|TMPDIR|LANG|LC_ALL|TZ|JAVA_HOME)$/i.test(name)))
    const env={...localEnv,SPRING_PROFILES_ACTIVE:role,LUNA_BASE:String(port),LUNA_PORT:String(port+i),
      LUNA_OUTBOUND:encode(outbound[role]),LUNA_TRUST:encode(trust[role]),LUNA_DB:role==='inventory'?db.replaceAll('\\','/'):'',LUNA_DEMO:String(demo),LUNA_BOT:role==='gateway'?bot:'',
      LUNA_STATIC:role==='gateway'?pathToFileURL(join(workspace,'web','dist')).href+'/':'classpath:/static/'}
    const child=spawn('java',['-Dhttp.maxConnections=64','-XX:+UseSerialGC','-XX:TieredStopAtLevel=1','-XX:ReservedCodeCacheSize=48m','-Xss512k','-Xms12m','-Xmx96m','-XX:ActiveProcessorCount=2','-Dfile.encoding=UTF-8','-jar',jar],{env,windowsHide:true,stdio:'inherit'})
    children.push(child)
    child.on('exit',code=>{if(!stopping){console.error(role+' 退出 '+code);process.exitCode=1;stop()}})
    child.on('error',err=>{console.error(err.message);process.exitCode=1;stop()})
  }
  await Promise.all(roles.map(async(role,i)=>{
    for(let t=0;t<150&&!stopping;t++){
      try{
        const r=await fetch('http://127.0.0.1:'+(port+i)+'/health',{signal:AbortSignal.timeout(2000)})
        if(r.ok&&(await r.json()).service===role)return
      }catch{}
      await delay(600)
    }
    throw Error(role+' 启动失败或超时')
  }))
  console.log('六个进程已启动 · '+url+' · Ctrl+C 统一停止')
  if(action==='browser'){
    try{ await (await import('./browser.cjs')).default(url,workspace) }finally{stop()}
  }else if(action==='test'){
    const disconnect=async()=>{
      stopping=true
      const inventory=children[1]
      await new Promise(resolve=>{inventory.once('exit',resolve);inventory.kill()})
    }
    try{ await smoke({url,port,bot,key:outbound.finance.inventory,disconnect}) }finally{stop()}
  } else if(!process.env.LUNA_BOT) console.log('如需启用 Koishi，请在启动前配置 LUNA_BOT。')
}
if(!['start','test','browser','build','serve'].includes(action))throw Error('支持 start / build / serve / test / browser')
if(action!=='serve'&&!process.argv.includes('--built'))build()
if(action!=='build') {
  try { await serve() } catch(error) { stop(); throw error }
}
