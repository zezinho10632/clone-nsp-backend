// Regenera os oráculos com o motor ORIGINAL; não lê dados da prévia.
// node src/test/resources/xray/generate-fixtures.cjs /caminho/proto/xray-core.js
const fs = require('node:fs'), vm = require('node:vm'), path = require('node:path');
const core = process.argv[2];
if (!core) throw new Error('Informe o caminho de xray-core.js original');
const defs = {}, engine = {};
vm.runInNewContext(fs.readFileSync(core, 'utf8'), { __defs: defs, __r: () => ({ consolidate: entries => ({ compliance: entries[0]?.compliance || {} }) }) });
defs['xray-core'](engine);
const { analyze, ruleReading, readingPrompt } = engine;
const sectors = [1,2,3].map((id,i) => ({id, name: 'UNIDADE TESTE '+['A','B','C'][i]}));
const fields = ['pulseira','comunicacao','medicacao','higiene','queda_adm','queda_dia','lp_adm','lp_dia'];
const row = (sector_id,month,values={},year=2030) => ({sector_id,year,month,...values});
const compliance = (s,m,v=99,y=2030) => row(s,m,Object.fromEntries(fields.map(f=>[f,v])),y);
const scope = {year:2030,from:1,to:6,sector:null};
function complete() {
 const D = {sectors,compliance:[],fall_risk:[],lp_risk:[],notif_total:[],notif_auto:[],adverse_events:[],notif_items:[],names:{classification:[],description:[],category:[]},monitorSent:[]};
 for(let m=1;m<=6;m++) {
   D.compliance.push({...compliance(1,m), pulseira:[90,9,88,76,64,52][m-1],comunicacao:[40,40,40,40,40,95][m-1],medicacao:null,higiene:[80,null,70,60,50,40][m-1],queda_adm:[101,90,80,70,60,50][m-1],queda_dia:30,lp_adm:50,lp_dia:50});
   D.compliance.push(compliance(1,m,99,2029)); D.compliance.at(-1).comunicacao=10;
   D.compliance.push(compliance(3,m));
   D.fall_risk.push(row(3,m,{avaliado_adm:100,alto:20,medio:30,baixo:50}));
   if(m!==6) D.lp_risk.push(row(3,m,{avaliado_adm:100,muito_alto:10,alto:10,moderado:20,medio:20,baixo:20,sem_risco:20}));
   D.notif_total.push(row(3,m,{qty:0}));
 }
 D.compliance.push(compliance(2,1,99,2029));
 D.fall_risk.push(row(1,1,{avaliado_adm:null,alto:50,medio:50,baixo:12.25}));
 // Nenhum bloco LP na A; detalhes sem total em Jan, total zero em Fev.
 for(let m=1;m<=6;m++) {
   if(m!==1) D.notif_total.push(row(1,m,{qty:m===2?0:m===6?12345:10}));
   for(const kind of ['classification','description','category']) D.notif_items.push({...row(1,m),kind,ref_id:1,qty:m===2?3:m===3?9:m===4?10:7});
 }
 D.notif_auto.push(row(1,2,{qty:3,pct:30}),row(1,3,{qty:11,pct:90}),row(1,4,{qty:3,pct:80.05}));
 D.adverse_events.push(row(1,4,{cases:1234,notifications:11}));
 for(const kind of ['classification','description','category']) D.names[kind]=[{id:1,name:'Teste ação'},{id:2,name:'TESTE ACAO'}];
 D.monitorSent.push({comp:'2030-06',sector_id:1,entries:[{compliance:{pulseira:99,higiene:99}}]});
 return D;
}
const fixtures = [];
fixtures.push({name:'all-rules',D:complete(),scope});
const gaps=complete();
for(const k of ['compliance','fall_risk','lp_risk','notif_total']) gaps[k]=gaps[k].filter(r=>!(r.sector_id===1&&r.year===2030&&r.month>=5));
fixtures.push({name:'gaps',D:gaps,scope});
fixtures.push({name:'no-data',D:{sectors,compliance:[],names:{}},scope});
// 4 unidades reportantes: ceil(4*.3)=2, portanto uma única unidade no mês não completa carga.
const four=[...sectors,{id:4,name:'UNIDADE TESTE D'}];
const threshold={sectors:four,compliance:four.map(s=>compliance(s.id,1)).concat([compliance(1,2),compliance(1,3),compliance(2,3)]),names:{}};
fixtures.push({name:'load-threshold',D:threshold,scope:{...scope,to:4}});
// Limiar exato: 1.5 não diverge; 0.5 não diverge; 35 dispara pico; 10 dispara queda.
const boundaries=complete();
boundaries.fall_risk[0].baixo=51.5;
boundaries.notif_auto=[row(1,4,{qty:3,pct:31.5})];
boundaries.monitorSent=[{comp:'2030-06',sector_id:1,entries:[{compliance:{pulseira:52.5}}]}];
boundaries.compliance.find(r=>r.sector_id===1&&r.year===2030&&r.month===6).pulseira=54;
fixtures.push({name:'boundaries',D:boundaries,scope});
// Somente ids/metadados são adaptados ao contrato camelCase; valores/textos vêm do motor.
for(const f of fixtures) {
 const R=analyze(f.D,f.scope), label=engine.scopeLabel(R.months.length?{...f.scope,from:R.months[0],to:R.months.at(-1)}:f.scope,null);
 // Mapeia explicitamente linhas para separar metadados dos valores, sem tocar nos nomes dos indicadores.
 const input={sectors:f.D.sectors.map(s=>({id:String(s.id),name:s.name}))};
 const blocks={compliance:'compliance',fall_risk:'fallRisk',lp_risk:'lpRisk',notif_total:'notifTotal',notif_auto:'notifAuto',adverse_events:'adverseEvents'};
 for(const [js,kt] of Object.entries(blocks)) input[kt]=(f.D[js]||[]).map(({sector_id,year,month,...values})=>({sectorId:String(sector_id),year,month,values}));
 input.notifItems=(f.D.notif_items||[]).map(({sector_id,ref_id,...v})=>({sectorId:String(sector_id),refId:String(ref_id),...v}));
 input.names=Object.fromEntries(Object.entries(f.D.names||{}).map(([k,v])=>[k,v.map(x=>({...x,id:String(x.id)}))]));
 input.monitorSent=(f.D.monitorSent||[]).map(u=>({comp:u.comp,sectorId:String(u.sector_id),compliance:u.entries[0].compliance}));
 const expected={...R,scopeLabel:label,reading:ruleReading({...R,scopeLabel:label}),prompt:readingPrompt({...R,scopeLabel:label})};
 // Rename só os metadados. Chaves como queda_adm em cells/hospMean continuam intactas.
 const output=JSON.parse(JSON.stringify(expected).replace(/"sector_id":(\d+)/g,'"sectorId":"$1"').replace(/"sector_id":null/g,'"sectorId":null'));
 fs.writeFileSync(path.join(__dirname,f.name+'.json'),JSON.stringify({data:input,scope:f.scope,expected:output},null,2)+'\n');
}
const covered=new Set(fixtures.flatMap(f=>analyze(f.D,f.scope).findings.map(f=>f.code)));
const required='UNIDADE_SEM_DADOS MES_SEM_LANCAMENTO SEM_DADOS CAMPO_VAZIO CAMPO_NUNCA_PREENCHIDO FORA_DA_FAIXA SOMA_DIFERENTE SEM_TOTAL NOTIFICACOES_NAO_BATEM DENOMINADOR_ZERO AUTO_MAIOR_QUE_TOTAL PERCENTUAL_DIVERGENTE EVENTO_MAIOR_QUE_TOTAL MES_REPETIDO POSSIVEL_ERRO_DIGITACAO CADASTRO_DUPLICADO QUEDA MELHORA PIOR_QUE_ANO_ANTERIOR MELHOR_QUE_ANO_ANTERIOR ABAIXO_DAS_UNIDADES FORA_DA_META PIORA_RECORRENTE REINCIDENCIA INCONSISTENCIAS_CONCENTRADAS RELATORIOS_DIVERGENTES'.split(' ');
const missing=required.filter(c=>!covered.has(c)); if(missing.length) throw new Error('Códigos sem fixture: '+missing);
console.log(`${fixtures.length} fixtures; ${covered.size} códigos cobertos.`);
