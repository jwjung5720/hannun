/* Shared pure learning rules: usable under file:// and in Node tests. */
(function(root){
  'use strict';
  const cards=[
    {id:'gimbap',category:'food',text:'김밥',meaning:'Gimbap',context:'Rice and fillings rolled in seaweed. Look for this sign when you want a quick meal.',image:'assets/gimbap.png',focus:[.35,.31,.33,.23],alt:'A neighborhood food shop with highlighted Korean lettering.'},
    {id:'pharmacy',category:'daily',text:'약국',meaning:'Pharmacy',context:'A place to buy medicines. This sign often appears beside a green cross.',image:'assets/pharmacy.png',focus:[.42,.13,.34,.22],alt:'A pharmacy storefront with highlighted Korean lettering.'},
    {id:'exit',category:'transport',text:'출구',meaning:'Exit',context:'The way out of a station or building. Follow the arrow to leave.',image:'assets/exit.png',focus:[.32,.35,.30,.24],alt:'A station sign with highlighted Korean lettering and a direction arrow.'}
  ];
  const categories={all:'All signs',food:'Food & cafés',shopping:'Shopping',transport:'Transport',daily:'Everyday signs'};
  function dateKey(date=new Date()) {return `${date.getFullYear()}-${String(date.getMonth()+1).padStart(2,'0')}-${String(date.getDate()).padStart(2,'0')}`;}
  function addDays(key,n){const [y,m,d]=key.split('-').map(Number);return dateKey(new Date(y,m-1,d+n,12));}
  function initial(){return {version:1,onboarded:false,onboardingStep:0,category:'all',theme:'forest',progress:{},session:null};}
  function available(state,mode,today){const selected=cards.filter(c=>state.category==='all'||c.category===state.category); const due=selected.filter(c=>state.progress[c.id]?.due<=today).sort((a,b)=>state.progress[a.id].due.localeCompare(state.progress[b.id].due));const fresh=selected.filter(c=>!state.progress[c.id]);return mode==='review'?due:mode==='practice'?selected:[...due,...fresh];}
  function plan(state,mode,today,random=Math.random){let list=available(state,mode,today);if(mode==='today'){const due=list.filter(c=>state.progress[c.id]);const fresh=list.filter(c=>!state.progress[c.id]);for(let i=fresh.length-1;i>0;i--){const j=Math.floor(random()*(i+1));[fresh[i],fresh[j]]=[fresh[j],fresh[i]];}list=[...due,...fresh];}return list.slice(0,10).map(c=>c.id);}
  function start(state,mode,today,id){const ids=plan(state,mode,today);if(!ids.length)return false;state.session={id,mode,category:state.category,ids,index:0,ratings:[],skipped:0,status:'active'};return true;}
  function rate(state,direction,today){const s=state.session;if(!s||s.status!=='active'||s.index>=s.ids.length)return false;const cardId=s.ids[s.index];const previous=state.progress[cardId]?{...state.progress[cardId]}:null;const known=direction==='right'?(previous?.known||0)+1:0;const days=direction==='left'?1:[3,7,14,30][Math.min(known-1,3)];state.progress[cardId]={known,due:addDays(today,days),last:direction};s.ratings.push({cardId,direction,previous});s.index++;if(s.index===s.ids.length)s.status='result_pending';return true;}
  function undo(state){const s=state.session;if(!s||!s.ratings.length)return false;const rating=s.ratings.pop();if(rating.previous)state.progress[rating.cardId]=rating.previous;else delete state.progress[rating.cardId];s.index--;s.status='active';return true;}
  function skip(state){const s=state.session;if(!s||s.status!=='active')return false;s.ids.splice(s.index,1);s.skipped++;if(s.index===s.ids.length)s.status=s.ratings.length?'result_pending':'unavailable';return true;}
  function counts(state,today){return {today:available(state,'today',today).length,review:available(state,'review',today).length,explored:cards.filter(c=>state.progress[c.id]).length,total:cards.length};}
  const api={cards,categories,dateKey,addDays,initial,available,plan,start,rate,undo,skip,counts};root.Hannun=api;if(typeof module!=='undefined')module.exports=api;
})(typeof window!=='undefined'?window:globalThis);
