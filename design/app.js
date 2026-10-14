(function(){
  'use strict';
  const D=window.Hannun, KEY='hannun.prototype.v1';
  const app=document.getElementById('app'), modalRoot=document.getElementById('modal-root');
  let state=D.initial(),route='home',revealed=false,answer=null,undoAllowed=false,busy=false,imageError=false,audioError='',sampleResult=false,dayOffset=0;
  let returnRoute='home',modalReturnFocus=null,toastTimer,playing=false,dragCleanup=null,localAudio=null;
  try{const saved=JSON.parse(localStorage.getItem(KEY)||'null');if(saved?.version===1&&saved.progress&&D.categories[saved.category]){state={...state,...saved};if(state.session?.ids?.some(id=>!D.cards.some(c=>c.id===id)))state.session=null;if(state.session?.status==='result_pending')state.session.status='completed';}}
  catch(_){notify('Local progress could not be read. This preview is using temporary progress.');}
  document.documentElement.dataset.theme=state.theme;
  document.getElementById('theme').value=state.theme;
  const paths={arrow:'<path d="M5 12h14m-6-6 6 6-6 6"/>',left:'<path d="M19 12H5m6-6-6 6 6 6"/>',close:'<path d="m6 6 12 12M18 6 6 18"/>',settings:'<path d="M4 3v7m0 4v7M12 3v11m0 4v3M20 3v3m0 4v11M1 10h6m2 8h6m2-12h6"/>',sound:'<path d="m11 4-5 4H3v8h3l5 4V4zm4 4a6 6 0 0 1 0 8m3-11a10 10 0 0 1 0 14"/>',stop:'<rect x="6" y="6" width="12" height="12" rx="1"/>',undo:'<path d="M9 6 4 11l5 5M4 11h9a6 6 0 0 1 0 12" transform="translate(0 -3)"/>',more:'<circle cx="5" cy="12" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/>',book:'<path d="M12 6c-3-2-6-2-9-1v15c3-1 6-1 9 1 3-2 6-2 9-1V5c-3-1-6-1-9 1zm0 0v15"/>',zoom:'<circle cx="10" cy="10" r="6"/><path d="m15 15 6 6M7 10h6m-3-3v6"/>',clock:'<circle cx="12" cy="12" r="9"/><path d="M12 6v6l4 2"/>',leaf:'<path d="M5 19c-7-8 3-15 15-15 0 12-7 21-15 15zm0 0L16 8"/>',mail:'<rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 7 9 6 9-6"/>',check:'<path d="m5 12 5 5 9-10"/>',wifi:'<path d="M4 9c5-4 11-4 16 0M7 12c3-3 7-3 10 0m-7 3c1-1 3-1 4 0"/><circle cx="12" cy="18" r="1"/>'};
  const icon=(name)=>`<svg class="icon" viewBox="0 0 24 24" aria-hidden="true">${paths[name]||paths.arrow}</svg>`;
  const logo=()=>'<span class="wordmark"><span class="brand-mark">한</span> hannun<span class="brand-dot">.</span></span>';
  const esc=(v)=>String(v).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  function today(){return D.addDays(D.dateKey(),dayOffset);}
  function notify(message){const el=document.getElementById('toast');el.textContent=message;el.classList.add('visible');clearTimeout(toastTimer);toastTimer=setTimeout(()=>el.classList.remove('visible'),4000);}
  function persist(next){try{localStorage.setItem(KEY,JSON.stringify(next));state=next;return true;}catch(_){notify('Your progress wasn’t saved. Allow local storage or free up space, then try again.');return false;}}
  function mutate(fn){const next=JSON.parse(JSON.stringify(state));fn(next);return persist(next);}
  function stopAudio(){if(localAudio){localAudio.onended=null;localAudio.onerror=null;localAudio.pause();localAudio.currentTime=0;localAudio=null;}if(window.speechSynthesis)window.speechSynthesis.cancel();playing=false;}
  function navigate(next){stopAudio();if(next!=='learn')answer=null;closeModal(false);clearTimeout(toastTimer);document.getElementById('toast').classList.remove('visible');if(dragCleanup)dragCleanup();route=next;render();}
  function label(){const labels={home:'S10 / HOME',learn:revealed?'S21 / MEANING REVEALED':'S20 / SIGN CARD',result:'S30 / SESSION RESULT',onboarding:`S0${state.onboardingStep+1} / INTRODUCTION`,settings:'S40 / SETTINGS',privacy:'S42 / PRIVACY INFORMATION'};document.getElementById('screen-label').textContent=labels[route]||'';}
  function render(){label();app.setAttribute('aria-busy',String(busy));if(route==='home')home();else if(route==='onboarding')onboarding();else if(route==='learn')learn();else if(route==='result')result();else if(route==='settings')settings();else privacy();}
  function home(){
    const n=D.counts(state,today()),unfinished=state.session?.status==='active',amount=Math.min(n.today,10);
    app.innerHTML=`<header class="appbar">${logo()}<button class="icon-button" data-action="settings" aria-label="Settings">${icon('settings')}</button></header>
    <div class="scroll-content field-home"><div class="home-greeting"><span class="overline">YOUR KOREAN FIELD GUIDE</span><h2>Find your way.</h2><p>Signs for the places you need.</p></div>
    ${unfinished?`<section class="resume-card"><div><h3>Pick up where you left off.</h3><p>${state.session.index} of ${state.session.ids.length} signs reviewed</p></div><button class="button block" data-action="resume">Continue ${icon('arrow')}</button></section>`:''}
    <section class="hero-card field-cover"><div class="cover-photo"><img src="assets/exit.png" alt="A Korean station exit sign"><span class="cover-index">HANNUN / FIELD NOTES 01</span></div><div class="cover-body"><div class="cover-meta"><span>${D.categories[state.category]}</span><span>${amount||D.available(state,'practice',today()).length} signs</span></div><h3>${amount?'A short practice<br>before you head out.':'Keep the signs<br>fresh in your mind.'}</h3><button class="button block" data-start="${amount?'today':'practice'}">${amount?'Start learning':'Practice again'} ${icon('arrow')}</button></div></section>
    <div class="section-heading browse-heading">Choose a collection</div><div class="category-chips" role="group" aria-label="Choose a sign category">${Object.entries(D.categories).map(([key,name])=>`<button class="chip ${state.category===key?'selected':''}" data-category="${key}" aria-pressed="${state.category===key}">${name}</button>`).join('')}</div>
    <section class="review-card"><div class="review-icon">${icon('book')}</div><div><h3>${n.review?`${n.review} review${n.review>1?'s':''} waiting`:'No reviews due today'}</h3><p>${n.review?'Revisit the signs you’ve learned.':'Your next review will appear here.'}</p></div>${n.review?`<button class="icon-button" data-start="review" aria-label="Review ${n.review} signs">${icon('arrow')}</button>`:''}</section>
    <section class="progress-section"><div class="section-heading">Signs reviewed <small>${n.explored} / ${n.total}</small></div><div class="progress-track" role="progressbar" aria-label="Signs explored" aria-valuenow="${n.explored}" aria-valuemin="0" aria-valuemax="${n.total}"><span style="width:${n.explored/n.total*100}%"></span></div></section>
    <div class="offline-label">${icon('wifi')} Photos and audio saved on this device</div></div>`;
  }
  function begin(mode,confirmed=false){
    if(state.session?.status==='active'&&!confirmed){openDialog('Start a new session?','Your ratings will stay saved, but this unfinished session will be replaced.',[
      {text:'Resume previous',action:()=>resume()}, {text:'Start new',variant:'outlined',action:()=>begin(mode,true)}, {text:'Cancel',variant:'text',action:()=>closeModal()}]);return;}
    if(!D.available(state,mode,today()).length){notify('No signs are available in this category right now.');return;}
    if(mutate(s=>D.start(s,mode,today(),crypto.randomUUID?crypto.randomUUID():String(Date.now())))){revealed=false;undoAllowed=false;imageError=false;sampleResult=false;audioError='';navigate('learn');}
  }
  function resume(){revealed=false;undoAllowed=false;imageError=false;audioError='';navigate('learn');}
  function current(){return D.cards.find(c=>c.id===state.session?.ids[state.session.index]);}
  function flip(){const el=document.getElementById('recall-card');if(!el||busy)return;el.classList.remove('nudge');void el.offsetWidth;el.classList.add('nudge');notify('Swipe right if you know it, left if not — the meaning pops up either way.');}
  function stackCard(id,depth){const c=D.cards.find(x=>x.id===id);return `<div class="card-stack-bg stack-${depth}" aria-hidden="true">${c?`<div class="stack-photo" style="background-image:url('${c.image}')"></div>`:''}</div>`;}
  function answerSheet(){
    const c=D.cards.find(x=>x.id===answer.id),known=answer.direction==='right',last=state.session?.status==='result_pending';
    return `<div class="answer-backdrop" data-action="next-card"></div><section class="answer-sheet ${known?'known':'again'}" role="dialog" aria-modal="true" aria-labelledby="answer-title" id="answer-sheet"><div class="sheet-grip" aria-hidden="true"></div>
    <span class="answer-badge">${known?icon('check')+' Got it':icon('undo')+' Again tomorrow'}</span>
    <div class="answer-sign"><img src="${c.image}" alt="" aria-hidden="true"><div><div class="recall-korean" lang="ko">${esc(c.text)}</div><h2 class="recall-meaning" id="answer-title">${esc(c.meaning)}</h2></div></div>
    <p class="recall-context">${esc(c.context)}</p>
    <div class="answer-tools"><button class="action-round listen-button" data-action="listen" aria-label="${playing?'Stop':'Listen'}">${icon(playing?'stop':'sound')}<span class="sr-only">${playing?'Stop':'Listen'}</span></button><button class="text-link" data-action="phrase">Useful phrase</button></div>
    ${audioError?`<p class="audio-note" role="status">${esc(audioError)}</p>`:''}
    <button class="button block" data-action="next-card" id="next-card">${last?'See results':'Next card'} ${icon('arrow')}</button></section>`;
  }
  function learn(){
    if(state.session?.status==='result_pending'&&!answer){route='result';result();return;}
    const session=state.session,done=session?.status==='result_pending',card=done?null:current();if(!card&&!answer){unavailable();return;}
    const shown=done?session.ids.length:session.index;
    const segments=session.ids.map((id,i)=>`<span class="segment ${i<shown?'done':(i===shown?'active':'')}"></span>`).join('');
    const nextId=session.ids[session.index+1],afterId=session.ids[session.index+2];
    app.innerHTML=`<header class="appbar learn-toolbar"><button class="icon-button" data-action="leave" aria-label="Save and leave session">${icon('close')}</button><div class="learn-title" id="learn-focus" tabindex="-1">${Math.min(shown+1,session.ids.length)} / ${session.ids.length}<small>${D.categories[(card||D.cards.find(c=>c.id===answer.id)).category]}</small></div><button class="icon-button" data-action="undo" aria-label="Undo last rating" ${!undoAllowed||busy?'disabled':''}>${icon('undo')}</button></header>
    <div class="learn-progress"><div class="progress-track segment-track" role="progressbar" aria-label="Session progress" aria-valuemin="0" aria-valuemax="${session.ids.length}" aria-valuenow="${shown}">${segments}</div></div>
    <section class="recall-workspace">
    ${imageError&&card?`<div class="error-card" role="alert"><strong>This photo couldn’t load.</strong><button class="button block" data-action="retry-image">Retry image</button><button class="button outlined block" data-action="skip">Skip sign</button></div>`:
    `<div class="recall-shell">${done?'':stackCard(afterId,2)+stackCard(nextId,1)}${card?`<div class="recall-card question-face${answer?' waiting':' enter'}" id="recall-card" role="button" tabindex="0" aria-label="Sign: ${esc(card.text)}. Swipe right if you know it, left if not." aria-describedby="swipe-help">
    <div class="card-top"><span class="card-tag">${esc(D.categories[card.category])}</span><button class="icon-button recall-zoom" data-action="zoom" aria-label="Enlarge sign photo">${icon('zoom')}</button></div>
    <div class="card-photo-wrap"><img class="recall-photo" src="${card.image}" alt="${esc(card.alt)}" draggable="false"><div class="focus-region" aria-hidden="true" style="left:${card.focus[0]*100}%;top:${card.focus[1]*100}%;width:${card.focus[2]*100}%;height:${card.focus[3]*100}%"></div></div><div class="question-copy"><div class="recall-korean" lang="ko">${esc(card.text)}</div><span class="flip-hint" id="swipe-help">What does it mean? Swipe to check</span></div>
    <div class="swipe-label left" aria-hidden="true"><span>AGAIN</span></div><div class="swipe-label right" aria-hidden="true"><span>GOT IT</span></div></div>`:''}</div>`}
    <div class="swipe-chips" aria-hidden="true"><span class="chip-again">${icon('left')} Not sure</span><span class="chip-gotit">I know it ${icon('arrow')}</span></div></section>
    <footer class="rating-bar recall-footer"><div class="rating-actions"><button class="action-round" data-action="report" aria-label="Report this sign">${icon('more')}</button><button class="button secondary action-again" data-rate="left" ${busy||imageError||!card?'disabled':''}>${icon('close')} Again</button><button class="action-round listen-button" data-action="listen" ${busy||imageError||!card||answer?'disabled':''} aria-label="${playing?'Stop':'Listen'}">${icon(playing&&!answer?'stop':'sound')}<span class="sr-only">${playing&&!answer?'Stop':'Listen'}</span></button><button class="button known action-gotit" data-rate="right" ${busy||imageError||!card?'disabled':''}>${icon('check')} Got it</button></div></footer>
    ${answer?answerSheet():''}`;
    app.querySelector('.recall-workspace').inert=!!answer;app.querySelector('.recall-footer').inert=!!answer;app.querySelector('.learn-toolbar [data-action=leave]').inert=!!answer;
    const el=document.getElementById('recall-card');if(el){el.querySelector('img')?.addEventListener('error',()=>{imageError=true;render();},{once:true});if(!answer)bindSwipe(el);}
    if(answer)bindSheet(document.getElementById('answer-sheet'));
  }
  function bindSwipe(card){
    let active=false,x=0,y=0,dx=0,dy=0,locked=false,moved=false;const next=card.parentElement.querySelector('.stack-1');
    const reset=()=>{card.style.transform='';card.style.transition='';if(next){next.style.transform='';next.style.transition='';}card.querySelectorAll('.swipe-label').forEach(e=>e.style.opacity=0);active=false;};
    card.addEventListener('pointerdown',e=>{if(busy||e.button!==0||e.target.closest('button'))return;active=true;dx=dy=0;locked=moved=false;x=e.clientX;y=e.clientY;card.style.transition='none';if(next)next.style.transition='none';card.setPointerCapture(e.pointerId);});
    card.addEventListener('pointermove',e=>{if(!active)return;dx=e.clientX-x;dy=e.clientY-y;if(Math.hypot(dx,dy)>8)moved=true;if(!locked&&Math.abs(dx)>12&&Math.abs(dx)>Math.abs(dy)*1.3)locked=true;if(locked){const p=Math.min(1,Math.abs(dx)/120);card.style.transform=`translateX(${dx*.8}px) rotate(${dx/30}deg)`;if(next)next.style.transform=`translateY(${12-12*p}px) scale(${.94+.06*p})`;card.querySelector(dx<0?'.left':'.right').style.opacity=Math.min(1,Math.abs(dx)/65);card.querySelector(dx<0?'.right':'.left').style.opacity=0;}});
    card.addEventListener('pointerup',()=>{if(!active)return;active=false;const commit=locked&&Math.abs(dx)>=Math.max(56,Math.min(96,card.clientWidth*.2));const direction=dx<0?'left':'right';if(commit){fling(direction);}else{reset();if(!moved)flip();}});
    card.addEventListener('pointercancel',reset);
    card.addEventListener('keydown',e=>{if(e.target!==card)return;if(e.key==='Enter'||e.key===' '){e.preventDefault();flip();}else if(e.key==='ArrowLeft'||e.key==='ArrowRight'){e.preventDefault();rate(e.key==='ArrowLeft'?'left':'right');}});dragCleanup=reset;
  }
  function bindSheet(sheet){
    let y0=null,dy=0;sheet.addEventListener('pointerdown',e=>{if(e.target.closest('button'))return;y0=e.clientY;dy=0;sheet.style.transition='none';sheet.setPointerCapture(e.pointerId);});
    sheet.addEventListener('pointermove',e=>{if(y0===null)return;dy=Math.max(0,e.clientY-y0);sheet.style.transform=`translateY(${dy}px)`;});
    sheet.addEventListener('pointerup',()=>{if(y0===null)return;y0=null;sheet.style.transition='';if(dy>70)advance();else sheet.style.transform='';});
    sheet.addEventListener('keydown',e=>{if(e.key==='Escape'){e.preventDefault();advance();}});
    document.getElementById('next-card')?.focus({preventScroll:true});
  }
  const reduced=()=>window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  function fling(direction){
    const card=document.getElementById('recall-card');if(!card||busy||reduced()){rate(direction);return;}
    busy=true;const next=card.parentElement.querySelector('.stack-1');card.style.transition='transform .24s cubic-bezier(.4,0,.6,1),opacity .24s';card.style.transform=`translateX(${(direction==='left'?-1:1)*card.clientWidth*1.3}px) rotate(${direction==='left'?-18:18}deg)`;card.style.opacity='.4';card.querySelector('.'+direction).style.opacity=1;
    if(next){next.style.transition='transform .24s ease';next.style.transform='';}
    setTimeout(()=>{busy=false;rate(direction);},230);
  }
  function rate(direction){if(busy||imageError||route!=='learn'||answer)return;const card=current();if(!card)return;stopAudio();busy=true;if(mutate(s=>D.rate(s,direction,today()))){undoAllowed=true;revealed=false;audioError='';imageError=false;answer={id:card.id,direction};}busy=false;render();}
  function advance(){if(!answer)return;stopAudio();answer=null;audioError='';const sheet=document.getElementById('answer-sheet');
    const go=()=>{route=state.session?.status==='result_pending'?'result':'learn';render();document.getElementById('recall-card')?.focus({preventScroll:true});};
    if(sheet&&!reduced()){sheet.classList.add('leaving');app.querySelector('.answer-backdrop')?.classList.add('leaving');setTimeout(go,200);}else go();
  }
  function undo(){if(!undoAllowed||busy||sampleResult)return;stopAudio();busy=true;
    if(mutate(s=>D.undo(s))){answer=null;undoAllowed=false;revealed=false;imageError=false;audioError='';route='learn';notify('Last rating undone.');}busy=false;render();document.getElementById('learn-focus')?.focus({preventScroll:true});
  }
  function skip(){stopAudio();if(mutate(s=>D.skip(s))){undoAllowed=false;imageError=false;revealed=false;if(state.session.status==='result_pending')route='result';render();}}
  function unavailable(){app.innerHTML=`<header class="appbar"><button class="icon-button" data-action="finish" aria-label="Back to Home">${icon('left')}</button></header><div class="scroll-content empty-content"><h3>No signs available.</h3><p>These signs couldn’t be displayed. Your saved ratings are safe.</p><button class="button block" data-action="finish">Back to Home</button></div>`;}
  function leave(){stopAudio();openDialog('Save and leave?','Your completed signs are saved. You can resume this session from Home.',[{text:'Save & leave',action:()=>{undoAllowed=false;navigate('home');}},{text:'Keep learning',variant:'outlined',action:()=>closeModal()}]);}
  function listen(){
    if(playing){stopAudio();render();return;}
    const asset=window.HANNUN_AUDIO?.[answer?answer.id:current()?.id];
    if(asset){
      const audio=new Audio(asset.src);localAudio=audio;playing=true;audioError='';
      audio.onended=()=>{if(localAudio!==audio)return;localAudio=null;playing=false;if(route==='learn')render();};
      const failed=()=>{if(localAudio!==audio)return;localAudio=null;playing=false;audioError='This audio couldn’t play. Please try again.';if(route==='learn')render();};
      audio.onerror=failed;audio.play().catch(failed);render();return;
    }
    audioError='This pronunciation file is not available. Please try another sign.';render();
  }
  function finalize(){if(!sampleResult&&state.session?.status==='result_pending')mutate(s=>s.session.status='completed');undoAllowed=false;sampleResult=false;}
  function result(){
    label();const s=state.session;const ratings=sampleResult?[{direction:'right'},{direction:'right'},{direction:'left'}]:(s?.ratings||[]);const known=ratings.filter(r=>r.direction==='right').length,again=ratings.length-known;
    const mode=sampleResult?'today':s?.mode||'today', canNext=!sampleResult&&D.available({...state,category:s.category},mode,today()).length>0;
    app.innerHTML=`<header class="appbar">${logo()}<span class="overline">PRACTICE COMPLETE</span></header><div class="result-content"><div class="finish-art"><div class="finish-stamp"><small>TODAY’S PRACTICE</small><strong>${String(ratings.length).padStart(2,'0')}</strong><small>SIGNS REVIEWED</small></div></div><h2>Ready for<br>the next street.</h2><p>You explored ${ratings.length} sign${ratings.length===1?'':'s'}.</p>${sampleResult?'<p class="sample-note">Preview only · your progress is unchanged.</p>':''}<section class="result-stats"><div class="stat-row"><span>Got it</span><strong>${known}</strong></div><div class="stat-row"><span>Again</span><strong>${again}</strong></div></section><div class="result-note">${again?`${again} sign${again===1?'':'s'} to revisit tomorrow.`:'Your next reviews are scheduled.'}<br>Familiar signs return later for review.</div>${s?.skipped&&!sampleResult?`<p class="inline-note">${s.skipped} signs were skipped and weren’t counted.</p>`:''}${again&&!sampleResult?`<button class="button block" data-action="retry-missed">Practice missed signs (${again}) ${icon('arrow')}</button>`:''}${canNext?`<button class="button block" data-action="next-session">${mode==='practice'?'Practice again':'Next session'} ${icon('arrow')}</button>`:''}<button class="button ${canNext?'outlined ':''}block" data-action="finish">Back to Home ${icon('arrow')}</button><button class="undo-button" data-action="undo" ${undoAllowed&&!sampleResult?'':'disabled'}>${icon('undo')} Undo last swipe</button></div>`;
  }
  function onboarding(){
    const step=state.onboardingStep;
    const dots=`<div class="page-dots" aria-label="Step ${step+1} of 3">${[0,1,2].map(n=>`<span class="${n===step?'active':''}"></span>`).join('')}</div>`;
    app.innerHTML=`<header class="appbar">${step?`<button class="icon-button" data-action="onboard-back" aria-label="Previous step">${icon('left')}</button>`:logo()}<button class="button text" data-action="home" style="min-height:48px">Skip</button></header><div class="onboarding">
    ${step===0?`<span class="overline">WELCOME TO HANNUN</span><h2>A little Korean<br>for the road.</h2><p>For learners who can already read a little Hangul. Discover what everyday Korean signs mean.</p><div class="onboarding-photo"><img src="assets/restroom.png" alt="A sample Korean neighborhood shop sign."></div>`:
    step===1?`<span class="overline">ONE SIGN AT A TIME</span><h2>Know it?<br>Swipe.<br>Unsure? Tap.</h2><div class="instruction"><span class="step">01</span><div><strong>Give it a little read.</strong><p>Look at the sign and recall its meaning.</p></div></div><div class="instruction"><span class="step">02</span><div><strong>A little meaning.</strong><p>Unsure? Tap the card to see the meaning.</p></div></div><div class="instruction"><span class="step">03</span><div><strong>Your pace. Your choice.</strong><p>Know it? Swipe right. Again? Swipe left.</p></div></div>`:
    `<span class="overline">YOUR NEXT LITTLE DISCOVERY</span><h2>Ready when<br>you need it.</h2><p>No account needed. Learn at your own pace.</p><div class="choice-card"><strong>Your progress stays here.</strong><p>This design preview stores progress in your browser. No analytics are collected.</p><a href="#" data-action="privacy">Privacy information ${icon('arrow')}</a></div>`}
    <div class="bottom"><button class="button block" data-action="onboard-next">${step===2?'Let’s start':'Continue'} ${icon('arrow')}</button>${dots}</div></div>`;
  }
  function settings(){app.innerHTML=`<header class="appbar"><button class="icon-button" data-action="home" aria-label="Back to Home">${icon('left')}</button><h2 class="settings-title">Settings</h2><span style="width:48px"></span></header><div class="scroll-content">
    <section class="settings-group"><h3>Learning</h3><div class="settings-box"><div class="settings-row"><div>Explanation language<small>More languages are planned.</small></div><strong>English</strong></div><button class="settings-row" data-action="intro"><span>View introduction</span>${icon('arrow')}</button></div></section>
    <section class="settings-group"><h3>Privacy</h3><div class="settings-box"><div class="settings-row"><span>Usage analytics<small>Not collected in this preview.</small></span><strong>Off</strong></div><button class="settings-row" data-action="privacy">Privacy information ${icon('arrow')}</button></div></section>
    <section class="settings-group"><h3>Your progress</h3><div class="settings-box"><button class="settings-row danger" data-action="reset">Reset progress ${icon('undo')}</button></div><p class="settings-footnote">Progress is stored in this browser. Clearing browser data or changing browsers may remove it.</p></section>
    <section class="settings-group"><h3>Content</h3><div class="settings-box"><div class="settings-row"><span>Sample signs<small>Ten AI-generated travel sign photographs.</small></span><strong>v0.1</strong></div><div class="settings-row"><span>Available offline<small>All images are included with this file.</small></span>${icon('leaf')}</div></div></section>
    <section class="settings-group"><h3>Help & about</h3><div class="settings-box"><button class="settings-row" data-action="contact">Contact support ${icon('mail')}</button><div class="settings-row"><span>Hannun design preview</span><strong>0.1</strong></div></div></section></div>`;}
  function privacy(){app.innerHTML=`<header class="appbar"><button class="icon-button" data-action="privacy-back" aria-label="Back">${icon('left')}</button><h2 class="settings-title">Privacy</h2><span style="width:48px"></span></header><div class="scroll-content privacy-copy"><h3>A little learning, on your device.</h3><p>Your sign ratings, review dates, selected category, and unfinished session are stored in this browser’s local storage.</p><h3>No account. No tracking.</h3><p>This prototype sends no usage analytics and asks for no location, camera, microphone, or contact access.</p><h3>Listen to the included audio.</h3><p>Prepared pronunciation files play locally. This app does not send requests or credentials to Typecast. All ten pronunciations are prepared files. Eight use a Korean Windows voice and two use Typecast. No live speech generation runs. No audio recording is made.</p><h3>Reset your progress.</h3><p>Use Reset progress in Settings to remove your ratings, review schedule, and saved session. Clearing browser storage also removes these records.</p><h3>Reports in this preview.</h3><p>You can copy a card reference, but no reports or emails are sent. A support address will be added before release.</p><h3>About the photographs.</h3><p>The included images are fictional AI-generated examples for design review. They are not photographs of verified real locations.</p></div>`;}
  function closeModal(focus=true){if(!modalRoot.firstChild)return;modalRoot.innerHTML='';app.inert=false;document.removeEventListener('keydown',trapKeys);if(focus&&modalReturnFocus?.isConnected)modalReturnFocus.focus();}
  function trapKeys(e){if(e.key==='Escape'){e.preventDefault();closeModal();return;}if(e.key!=='Tab')return;const focusables=[...modalRoot.querySelectorAll('button:not(:disabled),a,input,select,[tabindex="0"]')].filter(el=>!el.hidden);const first=focusables[0],last=focusables[focusables.length-1];if(!first)return;if(e.shiftKey&&document.activeElement===first){e.preventDefault();last.focus();}else if(!e.shiftKey&&document.activeElement===last){e.preventDefault();first.focus();}}
  function openModal(content,sheet=false){stopAudio();modalReturnFocus=document.activeElement;app.inert=true;modalRoot.innerHTML=`<div class="modal-backdrop ${sheet?'sheet-backdrop':''}"><section class="dialog" role="dialog" aria-modal="true" aria-labelledby="dialog-title">${content}</section></div>`;modalRoot.querySelector('.modal-backdrop').addEventListener('click',e=>{if(e.target===e.currentTarget)closeModal();});document.addEventListener('keydown',trapKeys);modalRoot.querySelector('button,input,a')?.focus();}
  function openDialog(title,description,buttons){openModal(`<h2 id="dialog-title">${esc(title)}</h2><p>${esc(description)}</p>${buttons.map((b,i)=>`<button class="button block ${b.variant||''}" data-dialog="${i}">${esc(b.text)}</button>`).join('')}`);modalRoot.querySelectorAll('[data-dialog]').forEach(b=>b.addEventListener('click',()=>buttons[Number(b.dataset.dialog)].action()));}
  function zoom(){
    if(busy||imageError)return;const card=current();if(!card)return;stopAudio();modalReturnFocus=document.activeElement;app.inert=true;
    modalRoot.innerHTML=`<div class="modal-backdrop" style="padding:0"><section class="zoom-dialog" role="dialog" aria-modal="true" aria-labelledby="dialog-title"><header class="appbar"><h2 id="dialog-title" style="font-size:14px">Look a little closer.</h2><button class="icon-button" id="zoom-close" aria-label="Close photo">${icon('close')}</button></header><div class="zoom-viewport" id="zoom-viewport"><div id="zoom-image" class="zoom-image-wrap"><img src="${card.image}" alt="${card.alt}"><div class="zoom-focus-region" aria-hidden="true" style="left:${card.focus[0]*100}%;top:${card.focus[1]*100}%;width:${card.focus[2]*100}%;height:${card.focus[3]*100}%"></div></div></div><div class="zoom-controls"><label for="zoom-range">Zoom</label><input type="range" id="zoom-range" min="1" max="4" step=".1" value="1"><button id="zoom-reset">Reset</button><span>Pinch to zoom. Drag to move.</span></div></section></div>`;
    let scale=1,x=0,y=0,points=new Map(),previous=null;
    const img=document.getElementById('zoom-image'),range=document.getElementById('zoom-range'),viewport=document.getElementById('zoom-viewport');
    function update(){const maxX=viewport.clientWidth*(scale-1)/2,maxY=viewport.clientHeight*(scale-1)/2;x=Math.max(-maxX,Math.min(maxX,x));y=Math.max(-maxY,Math.min(maxY,y));img.style.transform=`translate(${x}px,${y}px) scale(${scale})`;range.value=scale;}
    range.oninput=()=>{scale=Number(range.value);update();};document.getElementById('zoom-reset').onclick=()=>{scale=1;x=y=0;update();};document.getElementById('zoom-close').onclick=()=>closeModal();
    viewport.onwheel=e=>{e.preventDefault();scale=Math.min(4,Math.max(1,scale-e.deltaY*.003));update();};viewport.ondblclick=()=>{scale=scale===1?2:1;update();};
    viewport.onpointerdown=e=>{viewport.setPointerCapture(e.pointerId);points.set(e.pointerId,{x:e.clientX,y:e.clientY});previous=null;};
    viewport.onpointermove=e=>{if(!points.has(e.pointerId))return;const old=points.get(e.pointerId);points.set(e.pointerId,{x:e.clientX,y:e.clientY});if(points.size===2){const [a,b]=[...points.values()],distance=Math.hypot(a.x-b.x,a.y-b.y);if(previous)scale=Math.max(1,Math.min(4,scale*distance/previous));previous=distance;}else{x+=e.clientX-old.x;y+=e.clientY-old.y;}update();};
    viewport.onpointerup=viewport.onpointercancel=e=>{points.delete(e.pointerId);previous=null;};document.addEventListener('keydown',trapKeys);document.getElementById('zoom-close').focus();
  }
  async function copy(text){try{await navigator.clipboard.writeText(text);notify('Details copied.');}catch(_){openModal(`<h2 id="dialog-title">Copy details</h2><p>Select and copy the reference below.</p><textarea readonly aria-label="Card details" style="width:100%;min-height:100px">${esc(text)}</textarea><button class="button block" id="copy-close">Done</button>`);document.getElementById('copy-close').onclick=()=>closeModal();modalRoot.querySelector('textarea').select();}}
  function report(){const card=current();if(!card)return;
    openModal(`<h2 id="dialog-title">Report a problem</h2><p>This preview can copy a card reference. Email reporting will be available after launch.</p>${['Wrong meaning','Wrong Korean text','Audio issue','Photo issue','Other'].map((type,i)=>`<label class="radio-option"><input type="radio" name="report" value="${type}"> ${type}</label>`).join('')}<p style="margin:16px 0 4px;font-size:11px">Card reference: ${card.id} · v0.1</p><button class="button block" id="copy-report" disabled>Copy details</button><button class="button text block" id="report-close">Cancel</button>`,true);
    modalRoot.querySelectorAll('input').forEach(r=>r.onchange=()=>document.getElementById('copy-report').disabled=false);document.getElementById('copy-report').onclick=()=>copy(`Hannun prototype\nCard: ${card.id}\nPack: demo-0.1\nIssue: ${modalRoot.querySelector('input:checked').value}`);document.getElementById('report-close').onclick=()=>closeModal();
  }
  const actions={
    settings:()=>navigate('settings'),home:()=>{undoAllowed=false;navigate('home');},all:()=>{if(mutate(s=>s.category='all'))render();},resume,
    reveal:flip,'next-card':advance,zoom,listen,undo,leave,report,phrase:()=>{const c=answer?D.cards.find(x=>x.id===answer.id):current();openDialog('Use it out there',c.cue+' — '+c.cueMeaning,[{text:'Done',action:()=>closeModal()}]);},'retry-missed':()=>{const ids=state.session.ratings.filter(r=>r.direction==='left').map(r=>r.cardId);if(mutate(s=>D.start(s,'practice',today(),String(Date.now()),ids))){undoAllowed=false;revealed=false;navigate('learn');}},
    'retry-image':()=>{imageError=false;render();},skip,
    finish:()=>{finalize();navigate('home');},'next-session':()=>{const mode=state.session.mode,category=state.session.category;finalize();mutate(s=>s.category=category);begin(mode);},
    intro:()=>{mutate(s=>s.onboardingStep=0);navigate('onboarding');},
    'onboard-back':()=>{if(mutate(s=>s.onboardingStep=Math.max(0,s.onboardingStep-1)))render();},
    'onboard-next':()=>{if(state.onboardingStep<2){if(mutate(s=>s.onboardingStep++))render();}else if(mutate(s=>s.onboarded=true))navigate('home');},
    privacy:()=>{returnRoute=route;navigate('privacy');},'privacy-back':()=>navigate(returnRoute),
    reset:()=>openDialog('Reset your progress?','This removes your ratings, review schedule, and saved session from this browser. Your theme will stay.',[{text:'Cancel',variant:'outlined',action:()=>closeModal()},{text:'Reset progress',variant:'danger',action:()=>{if(mutate(s=>{s.progress={};s.session=null;})){undoAllowed=false;dayOffset=0;closeModal();notify('Progress reset.');render();}}}]),
    contact:()=>openDialog('Support is coming.','This is an interactive design preview. A support address will be added before release. No message will be sent.',[{text:'Got it',action:()=>closeModal()}])
  };
  app.addEventListener('click',e=>{const button=e.target.closest('button,a');if(!button||button.disabled)return;if(button.dataset.action){e.preventDefault();actions[button.dataset.action]?.();}else if(button.dataset.category){if(mutate(s=>s.category=button.dataset.category))render();}else if(button.dataset.start)begin(button.dataset.start);else if(button.dataset.rate)rate(button.dataset.rate);});
  document.getElementById('theme').onchange=e=>{if(mutate(s=>s.theme=e.target.value))document.documentElement.dataset.theme=state.theme;};
  document.getElementById('preview-screen').onchange=e=>{
    if(route==='result'&&!sampleResult)finalize();undoAllowed=false;sampleResult=false;revealed=false;
    const view=e.target.value;if(view==='learn'||view==='meaning'){if(state.session?.status!=='active'){if(!D.available(state,'practice',today()).length)mutate(s=>s.category='all');begin('practice',true);}else resume();revealed=view==='meaning';render();}
    else if(view==='result'){sampleResult=true;navigate('result');}else if(view==='onboarding'){mutate(s=>s.onboardingStep=0);navigate('onboarding');}else navigate(view);
  };
  document.getElementById('advance-day').onclick=()=>{dayOffset++;navigate('home');notify(`Preview date: ${today()}. Review dates haven’t been changed.`);};
  document.getElementById('simulate-error').onclick=()=>{if(route!=='learn'){notify('Open a sign card first, then try the photo error state.');return;}imageError=true;render();};
  document.addEventListener('visibilitychange',()=>{if(document.hidden)stopAudio();});
  window.addEventListener('pagehide',stopAudio);
  window.addEventListener('online',()=>{if(route==='home')render();});window.addEventListener('offline',()=>{if(route==='home')render();});
  render();
})();
