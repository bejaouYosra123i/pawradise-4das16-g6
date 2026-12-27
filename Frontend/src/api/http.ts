import { getAccessToken } from '../auth/keycloak';

export class ApiError extends Error { constructor(public status:number, message:string, public unavailable=false, public body:unknown=null){super(message)} }
const base='/api';
export async function request<T>(path:string,init:RequestInit={}):Promise<T>{
  let token:string;
  try{token=await getAccessToken()}catch(e){throw new ApiError(401,e instanceof Error?e.message:'Keycloak authentication failed.',false,e)}
  try{
    const headers=new Headers(init.headers);
    if(!(init.body instanceof FormData)&&!headers.has('Content-Type'))headers.set('Content-Type','application/json');
    headers.set('Authorization',`Bearer ${token}`);
    const r=await fetch(base+path,{...init,headers});
    const data=await r.json().catch(()=>null);
    if(!r.ok)throw new ApiError(r.status,r.status===403?'You do not have permission to do that (an ADMIN role is required to delete reports).':data?.message||data?.error||`Request failed (${r.status})`,r.status===503||!!data?.service||!!data?.status,data);
    return data as T;
  }catch(e){if(e instanceof ApiError)throw e;throw new ApiError(0,'Gateway unavailable. Check that the services are running.',true)}
}
export const get=<T,>(p:string)=>request<T>(p); export const post=<T,>(p:string,b:unknown)=>request<T>(p,{method:'POST',body:JSON.stringify(b)}); export const put=<T,>(p:string,b:unknown)=>request<T>(p,{method:'PUT',body:JSON.stringify(b)}); export const del=<T,>(p:string)=>request<T>(p,{method:'DELETE'});
