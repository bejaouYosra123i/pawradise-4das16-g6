import { en } from '../../i18n/en';
import { Dropdown } from './FilterBar';
export default function ReportPagination({page,pages,size,total,onPage,onSize}:{page:number;pages:number;size:number;total:number;onPage:(n:number)=>void;onSize:(n:number)=>void}){
 const first=total?Math.min((page-1)*size+1,total):0,last=Math.min(page*size,total);
 return <footer className="pagination-bar"><span>{en.toolbar.showing} {first}–{last} {en.toolbar.of} {total}</span><Dropdown label={en.toolbar.perPage} value={String(size)} options={[12,24,48].map(n=>({value:String(n),label:String(n)}))} onChange={n=>onSize(Number(n))}/><nav aria-label={en.common.pagination}><button type="button" disabled={page<=1} onClick={()=>onPage(page-1)}>{en.common.previous}</button>{Array.from({length:pages},(_,i)=><button type="button" key={i+1} aria-current={page===i+1?'page':undefined} onClick={()=>onPage(i+1)}>{i+1}</button>)}<button type="button" disabled={page>=pages} onClick={()=>onPage(page+1)}>{en.common.next}</button></nav></footer>;
}
