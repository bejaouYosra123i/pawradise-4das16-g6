import { useEffect, useLayoutEffect, useMemo, useState } from 'react';
import { useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import L from 'leaflet';
import { Marker, Popup } from 'react-leaflet';
import { ConfirmDialog, Modal, Toast } from '../../components/ui';
import { lostFoundApi, type FoundInput, type LostInput, type Report, type UrgentLost } from '../../api/lostFound';
import { en } from '../../i18n/en';
import ReportWizard from './ReportWizard';
import LostFoundDetail from './LostFoundDetail';
import LeafletMap, { type Point } from './LeafletMap';
import ReportPagination from './ReportPagination';
import { FilterBar, type FilterValues } from './FilterBar';
import ReportCard from './ReportCard';
import './LostFoundList.css';
import { rememberListPosition, takeListPosition } from './listScroll';
import { useCurrentUser } from '../../hooks/useCurrentUser';
import { useSignInPrompt } from './useSignInPrompt';
import LostFoundError from './LostFoundError';

type Tab='ALL'|'LOST'|'FOUND'|'URGENT';type Kind='LOST'|'FOUND';type DistanceReport=Report&{distanceKm?:number};
const tabs:Tab[]=['ALL','LOST','FOUND','URGENT'];
function normalized(s?:string|null){return(s||'').trim().toLocaleLowerCase('en-GB')}
function supportedSpecies(s?:string|null){return ['dog','cat'].includes(normalized(s))}
function km(a:Point,b:Point){const rad=(n:number)=>n*Math.PI/180,R=6371,dLat=rad(b.latitude-a.latitude),dLon=rad(b.longitude-a.longitude),x=Math.sin(dLat/2)**2+Math.cos(rad(a.latitude))*Math.cos(rad(b.latitude))*Math.sin(dLon/2)**2;return 2*R*Math.asin(Math.sqrt(x))}
function markerIcon(report:Report){const urgent=!!report.injured||!!report.medicalPriority;const color=urgent?'#c73535':report.reportType==='LOST'?'#dc5546':'#32865b';return L.divIcon({className:'report-marker',html:`<span style="background:${color}"></span>`,iconSize:[24,24],iconAnchor:[12,12]})}
export default function LostFoundPage(){
 const user=useCurrentUser(), {requireSignIn,prompt}=useSignInPrompt();
 const {id}=useParams(),navigate=useNavigate(),location=useLocation(),qc=useQueryClient(),[params,setParams]=useSearchParams();
 const tab=(tabs.includes(params.get('tab') as Tab)?params.get('tab'):'ALL') as Tab,q=params.get('q')||'',sp=params.get('species')||'',status=params.get('status')||'',sort=params.get('sort')||'newest',page=Math.max(1,Number(params.get('page')||1)),size=([12,24,48].includes(Number(params.get('size')))?Number(params.get('size')):12),view=params.get('view')||'grid';
 const [kind,setKind]=useState<Kind|null>(null),[edit,setEdit]=useState<Report|null>(null),[deleteTarget,setDeleteTarget]=useState<Report|null>(null),[point,setPoint]=useState<Point|null>(null),[toast,setToast]=useState(''),[toastError,setToastError]=useState(false),[locError,setLocError]=useState(''),[locating,setLocating]=useState(false);
 const update=(values:Record<string,string|number|undefined>)=>{const p=new URLSearchParams(params);Object.entries(values).forEach(([k,v])=>v===undefined||v===''?p.delete(k):p.set(k,String(v)));setParams(p,{replace:true})};
 const all=useQuery({queryKey:['lost-found','reports',user.userId,user.staff],queryFn:()=>lostFoundApi.reports()}),urgent=useQuery({queryKey:['lost-found','urgent',user.userId,user.staff],queryFn:()=>lostFoundApi.urgent(),enabled:tab==='URGENT'});
  const reports=useMemo<DistanceReport[]>(()=>(tab==='URGENT'?[...(urgent.data||[]).map((x:UrgentLost)=>x.report),...(all.data||[]).filter((r:Report)=>r.reportType==='FOUND'&&(r.injured||r.medicalPriority))]:all.data||[]).filter((r:Report)=>supportedSpecies(r.animalType)).map((r:Report)=>({...r,distanceKm:point&&r.latitude!==null&&r.longitude!==null?km(point,{latitude:r.latitude,longitude:r.longitude}):undefined})),[tab,urgent.data,all.data,point]);
  const baseFiltered=useMemo<DistanceReport[]>(()=>reports.filter((r:DistanceReport)=>`${r.city||''} ${r.petName||''} ${r.breed||''}`.toLocaleLowerCase('en-GB').includes(q.toLocaleLowerCase('en-GB'))&&(!sp||normalized(r.animalType)===normalized(sp)||normalized(r.animalType).includes(normalized(sp)))&&(!status||r.status===status)),[reports,q,sp,status]);
  const filtered=useMemo<DistanceReport[]>(()=>baseFiltered.filter(r=>tab==='ALL'||tab==='URGENT'?tab==='ALL'||!!r.medicalPriority||!!r.injured:r.reportType===tab).sort((a,b)=>tab==='URGENT'?new Date(a.medicalDeadline||8640000000000000).getTime()-new Date(b.medicalDeadline||8640000000000000).getTime():sort==='oldest'?new Date(a.openedAt||0).getTime()-new Date(b.openedAt||0).getTime():sort==='nearest'&&point?(a.distanceKm??Infinity)-(b.distanceKm??Infinity):new Date(b.openedAt||0).getTime()-new Date(a.openedAt||0).getTime()),[baseFiltered,tab,sort,point]);
  const counts=useMemo(()=>{const source=((all.data||[]) as Report[]).filter((r:Report)=>supportedSpecies(r.animalType)&&`${r.city||''} ${r.petName||''} ${r.breed||''}`.toLocaleLowerCase('en-GB').includes(q.toLocaleLowerCase('en-GB'))&&(!sp||normalized(r.animalType).includes(normalized(sp)))&&(!status||r.status===status));return Object.fromEntries(tabs.map(t=>[t,source.filter((r:Report)=>t==='ALL'||t==='URGENT'?t==='ALL'||!!r.medicalPriority||!!r.injured:r.reportType===t).length])) as Record<Tab,number>},[all.data,q,sp,status]);
 const pages=Math.max(1,Math.ceil(filtered.length/size)),shown=filtered.slice((page-1)*size,page*size),loading=all.isLoading||(tab==='URGENT'&&urgent.isLoading);
 useLayoutEffect(()=>{
   if(id||loading)return;
   const y=takeListPosition(location.key);
   if(y!==undefined){window.scrollTo(0,y);const frame=requestAnimationFrame(()=>window.scrollTo(0,y));return()=>cancelAnimationFrame(frame)}
 },[id,loading,location.key]);
 useEffect(()=>{if(!loading&&page>pages){const next=new URLSearchParams(params);next.set('page',String(pages));setParams(next,{replace:true})}},[loading,page,pages,params,setParams]);
  function locate(values: Partial<FilterValues> = {}) {
    setLocError('');
    if(!navigator.geolocation){update({...values,page:1});setLocError(en.lost.locationError);return}
    setLocating(true);
    navigator.geolocation.getCurrentPosition(p=>{
      setPoint({latitude:p.coords.latitude,longitude:p.coords.longitude});setLocating(false);
      update({...values,sort:'nearest',page:1});
    },()=>{setLocating(false);update({...values,page:1});setLocError(en.lost.locationError)}, {timeout:10000});
  }
  function applyFilters(values: Partial<FilterValues>, wantNear: boolean) {
    if(wantNear && !point){locate(values);return}
    if(!wantNear && point){setPoint(null);setLocError('');update({...values,sort:values.sort==='nearest'?'newest':values.sort,page:1});return}
    update({...values,page:1});
  }
 function changedPage(n:number){update({page:n});window.scrollTo({top:0,behavior:'smooth'});}
  const create=useMutation({mutationFn:(v:{kind:Kind;report?:Report;data:LostInput|FoundInput})=>v.kind==='LOST'?v.report?lostFoundApi.lostUpdate(v.report.id,v.data as LostInput):lostFoundApi.lostCreate(v.data as LostInput):v.report?lostFoundApi.foundUpdate(v.report.id,v.data as FoundInput):lostFoundApi.foundCreate(v.data as FoundInput),onSuccess:(r:Report)=>{void qc.invalidateQueries({queryKey:['lost-found']});setKind(null);setEdit(null);setToast(edit?en.detail.updateSuccess:en.detail.createSuccess);navigate(`/perdus/${r.id}`)},onError:(e:Error)=>{setToast(e.message);setToastError(true)}});
  const remove=useMutation({mutationFn:(r:Report)=>r.reportType==='LOST'?lostFoundApi.lostDelete(r.id):lostFoundApi.foundDelete(r.id),onSuccess:()=>{void qc.invalidateQueries({queryKey:['lost-found']});setDeleteTarget(null);setToast(en.detail.deleteSuccess)},onError:(e:Error)=>{setToast(e.message);setToastError(true)}});
  const openReport=(id:number)=>{rememberListPosition(location.key);navigate(`/perdus/${id}`,{state:{returnTo:location.pathname+location.search}})};
  const card=(r:DistanceReport)=><ReportCard key={`${r.reportType}-${r.id}`} report={r} onOpen={()=>openReport(r.id)} onEdit={()=>{setEdit(r);setKind(r.reportType)}} onDelete={()=>setDeleteTarget(r)} onSaved={saved=>{setToastError(false);setToast(saved?'Report saved':'Report removed from saved')}}/>;
 if(id)return <>{prompt}<LostFoundDetail id={Number(id)} onEdit={r=>{setEdit(r);setKind(r.reportType)}} onDeleted={()=>void qc.invalidateQueries({queryKey:['lost-found']})}/>{edit&&<Modal title={en.detail.editReport} wide confirmClose onClose={()=>{setKind(null);setEdit(null)}}><ReportWizard key={edit.id} kind={edit.reportType} report={edit} pending={create.isPending} onSubmit={data=>create.mutate({kind:edit.reportType,report:edit,data})}/></Modal>}{toast&&<Toast message={toast} kind={toastError?'error':'success'} onClose={()=>setToast('')}/>}</>;
 const isPending=create.isPending,modalKind=edit?.reportType||kind;
 return <section className="module lost-found-page">{prompt}<header className="module-head"><div><span className="eyebrow">PAWRADISE · Animal reports</span><h1>{en.lost.title}</h1><p>{en.lost.subtitle}</p></div><div className="page-header-action"><button className="btn secondary" onClick={()=>requireSignIn(()=>{setEdit(null);setKind('FOUND')})}>{en.lost.createFound}</button><button className="btn primary" onClick={()=>requireSignIn(()=>{setEdit(null);setKind('LOST')})}>{en.lost.createLost}</button></div></header>
  <FilterBar value={{tab,q,species:sp,status,sort,view}} counts={counts} onChange={v=>update({...v,page:1})} near={!!point} locating={locating} onNear={()=>{if(point){setPoint(null);setLocError('');update({sort:'newest',page:1})}else locate()}} onApply={applyFilters} onReset={()=>{setPoint(null);setLocError('');update({tab:'ALL',q:'',species:'',status:'',sort:'newest',page:1})}} locationMessage={locError} first={filtered.length?Math.min((page-1)*size+1,filtered.length):0} last={Math.min(page*size,filtered.length)} total={filtered.length}/>
  {loading?<div className="report-grid">{Array.from({length:8},(_,i)=><div className="skeleton-card" key={i}/>)}</div>:all.isError||(tab==='URGENT'&&urgent.isError)?<LostFoundError error={all.error || urgent.error} retry={()=>{if(all.isError)void all.refetch();if(tab==='URGENT'&&urgent.isError)void urgent.refetch()}}/>:filtered.length===0?<div className="empty-illustration"><span aria-hidden="true">🐾</span><h2>{en.lost.empty}</h2><p>{en.lost.emptyBody}</p><button className="btn primary" onClick={()=>requireSignIn(()=>{setKind('LOST');setEdit(null)})}>{en.lost.reportLost}</button></div>:view==='map'?<div className="map-view"><LeafletMap value={point} interactive={false}>{filtered.filter(r=>r.latitude!==null&&r.longitude!==null).map(r=><Marker key={r.id} position={[r.latitude!,r.longitude!]} icon={markerIcon(r)}><Popup><div className="map-popup">{r.photoUrl&&<img src={r.photoUrl.startsWith('/lost-found/')?`/api${r.photoUrl}`:r.photoUrl} alt={r.petName||r.animalType||en.lost.unnamed}/>}<strong>{r.petName||en.lost.unnamed}</strong><button className="btn secondary" onClick={()=>openReport(r.id)}>{en.lost.details}</button></div></Popup></Marker>)}</LeafletMap></div>:<div className="report-grid">{shown.map(card)}</div>}
  {!loading&&filtered.length>0&&<ReportPagination page={page} pages={pages} total={filtered.length} size={size} onPage={changedPage} onSize={n=>update({size:n,page:1})}/>}
  {modalKind&&<Modal title={edit?en.detail.editReport:modalKind==='LOST'?en.lost.createLost:en.lost.createFound} wide confirmClose onClose={()=>{setKind(null);setEdit(null)}}><ReportWizard key={`${modalKind}-${edit?.id||'new'}`} kind={modalKind} report={edit||undefined} pending={isPending} onSubmit={data=>create.mutate({kind:modalKind,report:edit||undefined,data})}/></Modal>}{deleteTarget&&<ConfirmDialog title="Delete report" message="Delete this report? This cannot be undone." confirmLabel={en.common.delete} onCancel={()=>setDeleteTarget(null)} onConfirm={()=>remove.mutate(deleteTarget)}/ >}{toast&&<Toast message={toast} kind={toastError?'error':'success'} onClose={()=>setToast('')}/>}
 </section>;
}




