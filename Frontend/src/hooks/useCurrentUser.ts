import { en } from '../i18n/en';
export function useCurrentUser(){
 const key='pawradise-profile';
 let profile:{name?:string;email?:string;phone?:string}={};
 try{profile=JSON.parse(localStorage.getItem(key)||'{}')}catch{profile={}}
 return {userId:profile.email?.trim()||profile.name?.trim()||'demo-user'};
}
export const t=en;
