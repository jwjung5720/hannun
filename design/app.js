(function(){
  'use strict';
  const D=window.Hannun, KEY='hannun.prototype.v1';
  const app=document.getElementById('app'), modalRoot=document.getElementById('modal-root');
  let state=D.initial(),route='home',revealed=false,undoAllowed=false,busy=false,imageError=false,audioError='',sampleResult=false,dayOffset=0;
  let returnRoute='home',modalReturnFocus=null,toastTimer,playing=false,dragCleanup=null,localAudio=null;
  try{const saved=JSON.parse(localStorage.getItem(KEY)||'null');if(saved?.version===1&&saved.progress&&D.categories[saved.category]){state={...state,...saved};if(state.session?.status==='result_pending')state.session.status='completed';}}
  catch(_){notify('Local progress could not be read. This preview is using temporary progress.');}
  document.documentElement.dataset.theme=state.theme;
  document.getElementById('theme').value=state.theme;
  const paths={arrow:'<path d="M5 12h14m-6-6 6 6-6 6"/>',left:'<path d="M19 12H5m6-6-6 6 6 6"/>',close:'<path d="m6 6 12 12M18 6 6 18"/>',settings:'<path d="M4 3v7m0 4v7M12 3v11m0 4v3M20 3v3m0 4v11M1 10h6m2 8h6m2-12h6"/>',sound:'<path d="m11 4-5 4H3v8h3l5 4V4zm4 4a6 6 0 0 1 0 8m3-11a10 10 0 0 1 0 14"/>',stop:'<rect x="6" y="6" width="12" height="12" rx="1"/>',undo:'<path d="M9 6 4 11l5 5M4 11h9a6 6 0 0 1 0 12" transform="translate(0 -3)"/>',more:'<circle cx="5" cy="12" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/>',book:'<path d="M12 6c-3-2-6-2-9-1v15c3-1 6-1 9 1 3-2 6-2 9-1V5c-3-1-6-1-9 1zm0 0v15"/>',zoom:'<circle cx="10" cy="10" r="6"/><path d="m15 15 6 6M7 10h6m-3-3v6"/>',clock:'<circle cx="12" cy="12" r="9"/><path d="M12 6v6l4 2"/>',leaf:'<path d="M5 19c-7-8 3-15 15-15 0 12-7 21-15 15zm0 0L16 8"/>',mail:'<rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 7 9 6 9-6"/>',wifi:'<path d="M4 9c5-4 11-4 16 0M7 12c3-3 7-3 10 0m-7 3c1-1 3-1 4 0"/><circle cx="12" cy="18" r="1"/>'};
  const icon=(name)=>`<svg class="icon" viewBox="0 0 24 24" aria-hidden="true">${paths[name]||paths.arrow}</svg>`;
  const logo=()=>'<span class="wordmark"><span class="brand-mark">한</span> hannun<span class="brand-dot">.</span></span>';
  const esc=(v)=>String(v).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  function today(){return D.addDays(D.dateKey(),dayOffset);}
  function notify(message){const el=document.getElementById('toast');el.textContent=message;el.classList.add('visible');clearTimeout(toastTimer);toastTimer=setTimeout(()=>el.classList.remove('visible'),4000);}
  function persist(next){try{localStorage.setItem(KEY,JSON.stringify(next));state=next;return true;}catch(_){notify('Your progress wasn’t saved. Allow local storage or free up space, then try again.');return false;}}
  function mutate(fn){const next=JSON.parse(JSON.stringify(state));fn(next);return persist(next);}
  function stopAudio(){if(localAudio){localAudio.onended=null;localAudio.onerror=null;localAudio.pause();localAudio.currentTime=0;localAudio=null;}if(window.speechSynthesis)window.speechSynthesis.cancel();playing=false;}
  function navigate(next){stopAudio();closeModal(false);clearTimeout(toastTimer);document.getElementById('toast').classList.remove('visible');if(dragCleanup)dragCleanup();route=next;render();}
  function label(){const labels={home:'S10 / HOME',learn:revealed?'S21 / MEANING REVEALED':'S20 / SIGN CARD',result:'S30 / SESSION RESULT',onboarding:`S0${state.onboardingStep+1} / INTRODUCTION`,settings:'S40 / SETTINGS',privacy:'S42 / PRIVACY INFORMATION'};document.getElementById('screen-label').textContent=labels[route]||'';}
  function render(){label();app.setAttribute('aria-busy',String(busy));if(route==='home')home();else if(route==='onboarding')onboarding();else if(route==='learn')learn();else if(route==='result')result();else if(route==='settings')settings();else privacy();}
  function home(){
    const n=D.counts(state,today()), unfinished=state.session?.status==='active';
    const amount=Math.min(n.today,10), categoryCards=D.cards.filter(c=>state.category==='all'||c.category===state.category);
    app.innerHTML=`<header class="appbar">${logo()}<button class="icon-button" data-action="settings" aria-label="Settings">${icon('settings')}</button></header>
    <div class="scroll-content"><div class="home-greeting"><span class="overline">YOUR EVERYDAY KOREAN</span><h2>See Korea.<br>Read a little more.</h2><p>Small signs. New discoveries.</p></div>
    <div class="category-chips" role="group" aria-label="Choose a sign category">${Object.entries(D.categories).map(([key,name])=>`<button class="chip ${state.category===key?'selected':''}" data-category="${key}" aria-pressed="${state.category===key}">${name}</button>`).join('')}</div>
    ${unfinished?`<section class="resume-card"><h3>Your next discovery is waiting.</h3><p>${D.categories[state.session.category]} · ${state.session.index} of ${state.session.ids.length} completed</p><button class="button block" data-action="resume">Resume session ${icon('arrow')}</button></section>`:''}
    ${!categoryCards.length?`<section class="hero-card"><span class="overline">A LITTLE MORE IS ON THE WAY</span><h3>No signs here yet.</h3><p>This concept has three sample signs. Try another category.</p><button class="button block" data-action="all">Explore all signs ${icon('arrow')}</button></section>`:
    `<section class="hero-card"><span class="overline">${amount?'TODAY’S DISCOVERIES':'ALL CAUGHT UP'}</span><span class="hero-number">${amount?String(amount).padStart(2,'0'):icon('leaf')}</span><h3>${amount?'A few signs,<br>a little closer.':'Take it all<br>in again.'}</h3><p>${amount?`${amount} signs · About ${Math.max(1,Math.ceil(amount*.3))} minute${amount>3?'s':''} · ${Math.min(amount,n.review)} review${n.review===1?'':'s'}`:'No new signs or reviews due today.'}</p><button class="button block" data-start="${amount?'today':'practice'}">${amount?'Start learning':'Practice again'} ${icon('arrow')}</button></section>`}
    <section class="review-card"><div class="review-icon">${icon('book')}</div><div><h3>${n.review?`${n.review} review${n.review>1?'s':''} waiting`:'Nothing to review yet'}</h3><p>${n.review?'A familiar sign, a fresh look.':'Your signs will return when they’re due.'}</p></div>${n.review?`<button class="icon-button" data-start="review" aria-label="Review ${n.review} signs">${icon('arrow')}</button>`:''}</section>
    <section class="progress-section"><div class="section-heading">Your little discoveries <small>${n.explored} / ${n.total}</small></div><div class="progress-track" role="progressbar" aria-label="Signs explored" aria-valuenow="${n.explored}" aria-valuemin="0" aria-valuemax="${n.total}"><span style="width:${n.explored/n.total*100}%"></span></div><p>${n.explored} of ${n.total} sample signs explored. One at a time.</p></section>
    <div class="offline-label">${icon('leaf')} ${navigator.onLine?'Ready wherever you wander. No account needed.':'Offline — your signs are ready.'}</div></div>`;
  }
  function begin(mode,confirmed=false){
    if(state.session?.status==='active'&&!confirmed){openDialog('Start a new session?','Your ratings will stay saved, but this unfinished session will be replaced.',[
      {text:'Resume previous',action:()=>resume()}, {text:'Start new',variant:'outlined',action:()=>begin(mode,true)}, {text:'Cancel',variant:'text',action:()=>closeModal()}]);return;}
    if(!D.available(state,mode,today()).length){notify('No signs are available in this category right now.');return;}
    if(mutate(s=>D.start(s,mode,today(),crypto.randomUUID?crypto.randomUUID():String(Date.now())))){revealed=false;undoAllowed=false;imageError=false;sampleResult=false;audioError='';navigate('learn');}
  }
  function resume(){revealed=false;undoAllowed=false;imageError=false;audioError='';navigate('learn');}
  function current(){return D.cards.find(c=>c.id===state.session?.ids[state.session.index]);}
  function learn(){
    if(state.session?.status==='result_pending'){route='result';result();return;}
    const card=current();if(!card){unavailable();return;}
    const s=state.session,completed=s.ratings.length;
    app.innerHTML=`<header class="appbar learn-toolbar"><button class="icon-button" data-action="leave" aria-label="Save and leave session" ${busy?'disabled':''}>${icon('close')}</button><div class="learn-title" tabindex="-1" id="learn-focus">${s.index+1} of ${s.ids.length}<small>A little Korean, every day.</small></div><button class="icon-button" data-action="report" aria-label="Report a problem with this sign" ${busy?'disabled':''}>${icon('more')}</button></header>
    <div class="learn-progress"><div class="progress-track" role="progressbar" aria-label="Session progress" aria-valuemin="0" aria-valuemax="${s.ids.length}" aria-valuenow="${completed}"><span style="width:${completed/s.ids.length*100}%"></span></div></div>
    <div class="learn-body"><div class="learn-category"><span>${D.categories[card.category]}</span><span>${state.progress[card.id]?'A FAMILIAR DISCOVERY':'A NEW DISCOVERY'}</span></div>
    ${imageError?`<div class="error-card" role="alert"><strong>This photo couldn’t load.</strong><p>Try again, or skip this sign.</p><button class="button block" data-action="retry-image">Retry image</button><button class="button outlined block" data-action="skip">Skip sign</button></div>`:
    `<div class="photo-card" id="photo-card" role="button" tabindex="0" aria-label="${card.alt} Activate to enlarge." ${busy?'aria-disabled="true"':''}><img src="${card.image}" alt="" draggable="false"><div class="focus-region" style="left:${card.focus[0]*100}%;top:${card.focus[1]*100}%;width:${card.focus[2]*100}%;height:${card.focus[3]*100}%" aria-hidden="true"></div><div class="swipe-label left" aria-hidden="true"><span>Study again</span></div><div class="swipe-label right" aria-hidden="true"><span>I know this</span></div></div><div class="photo-caption"><span>Read the highlighted words.</span><span>${icon('zoom')} Tap to zoom</span></div>`}
    <div class="reveal-controls"><button class="button tonal" data-action="reveal" aria-expanded="${revealed}" aria-controls="meaning-content" ${imageError||busy?'disabled':''}>${revealed?'Hide meaning':'Show meaning'}</button><button class="listen-button" data-action="listen" ${busy||imageError?'disabled':''}>${icon(playing?'stop':'sound')} ${playing?'Stop':'Listen'}</button></div>
    ${audioError?`<p class="audio-note" role="status">${esc(audioError)}</p>`:''}
    ${revealed?`<section class="meaning-card" id="meaning-content"><div class="korean" lang="ko">${card.text}</div><h3>${card.meaning}</h3><div class="context-label">OUT IN THE EVERYDAY</div><p>${card.context}</p></section>`:`<p class="read-hint">“A small sign can open<br>a whole new place.”</p>`}
    ${s.skipped?`<p class="inline-note">${s.skipped} sign${s.skipped>1?'s':''} skipped, not counted.</p>`:''}
    ${completed===0?'<p class="tutorial-hint">Swipe the photo or use the buttons below.</p>':''}</div>
    <footer class="rating-bar"><div class="rating-actions"><button class="button secondary" data-rate="left" ${busy||imageError?'disabled':''}>${icon('left')} Study again</button><button class="button known" data-rate="right" ${busy||imageError?'disabled':''}>${icon('arrow')} I know this</button></div><button class="undo-button" data-action="undo" ${!undoAllowed||busy?'disabled':''}>${icon('undo')} Undo last swipe</button></footer>`;
    if(!imageError){const photo=document.getElementById('photo-card');photo.querySelector('img').addEventListener('error',()=>{imageError=true;render();},{once:true});bindSwipe(photo);}
  }
  function bindSwipe(photo){
    let active=false,startX=0,startY=0,dx=0,locked=false,hadDrag=false;
    const reset=()=>{photo.style.transform='';photo.querySelectorAll('.swipe-label').forEach(e=>e.style.opacity=0);active=false;locked=false;};
    photo.addEventListener('pointerdown',e=>{if(busy||e.button!==0)return;active=true;dx=0;hadDrag=false;locked=false;startX=e.clientX;startY=e.clientY;photo.setPointerCapture(e.pointerId);});
    photo.addEventListener('pointermove',e=>{if(!active)return;dx=e.clientX-startX;const dy=e.clientY-startY;if(!locked&&Math.abs(dx)>12&&Math.abs(dx)>1.3*Math.abs(dy)){locked=true;hadDrag=true;stopAudio();}if(locked){photo.style.transform=`translateX(${dx*.75}px) rotate(${dx/35}deg)`;photo.querySelector('.left').style.opacity=dx<0?Math.min(1,Math.abs(dx)/80):0;photo.querySelector('.right').style.opacity=dx>0?Math.min(1,dx/80):0;}});
    photo.addEventListener('pointerup',()=>{if(!active)return;const commit=locked&&Math.abs(dx)>=photo.clientWidth*.25;const direction=dx<0?'left':'right';reset();if(commit)rate(direction);else if(!hadDrag)zoom();});
    photo.addEventListener('pointercancel',reset);
    photo.addEventListener('keydown',e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();zoom();}});
    dragCleanup=reset;
  }
  function rate(direction){if(busy||imageError||route!=='learn')return;stopAudio();busy=true;render();
    requestAnimationFrame(()=>{if(mutate(s=>D.rate(s,direction,today()))){undoAllowed=true;revealed=false;audioError='';imageError=false;route=state.session.status==='result_pending'?'result':'learn';}busy=false;render();document.getElementById('learn-focus')?.focus({preventScroll:true});});
  }
  function undo(){if(!undoAllowed||busy||sampleResult)return;stopAudio();busy=true;
    if(mutate(s=>D.undo(s))){undoAllowed=false;revealed=false;imageError=false;audioError='';route='learn';notify('Last rating undone.');}busy=false;render();document.getElementById('learn-focus')?.focus({preventScroll:true});
  }
  function skip(){stopAudio();if(mutate(s=>D.skip(s))){undoAllowed=false;imageError=false;revealed=false;if(state.session.status==='result_pending')route='result';render();}}
  function unavailable(){app.innerHTML=`<header class="appbar"><button class="icon-button" data-action="finish" aria-label="Back to Home">${icon('left')}</button></header><div class="scroll-content empty-content"><h3>No signs available.</h3><p>These signs couldn’t be displayed. Your saved ratings are safe.</p><button class="button block" data-action="finish">Back to Home</button></div>`;}
  function leave(){stopAudio();openDialog('Save and leave?','Your completed signs are saved. You can resume this session from Home.',[{text:'Save & leave',action:()=>{undoAllowed=false;navigate('home');}},{text:'Keep learning',variant:'outlined',action:()=>closeModal()}]);}
  function listen(){
    if(playing){stopAudio();render();return;}
    const asset=window.HANNUN_AUDIO?.[current().id];
    if(asset){
      const audio=new Audio(asset.src);localAudio=audio;playing=true;audioError='';
      audio.onended=()=>{if(localAudio!==audio)return;localAudio=null;playing=false;if(route==='learn')render();};
      const failed=()=>{if(localAudio!==audio)return;localAudio=null;playing=false;audioError='This audio couldn’t play. Please try again.';if(route==='learn')render();};
      audio.onerror=failed;audio.play().catch(failed);render();return;
    }
    if(!('speechSynthesis' in window)){audioError='Korean audio isn’t supported in this browser.';render();return;}
    const voice=speechSynthesis.getVoices().find(v=>v.lang.startsWith('ko'));
    if(!voice){audioError='No Korean voice is installed. The meaning is still available.';render();return;}
    const phrase=new SpeechSynthesisUtterance(current().text);phrase.lang='ko-KR';phrase.voice=voice;phrase.rate=.85;playing=true;audioError='';
    phrase.onend=()=>{playing=false;if(route==='learn')render();};phrase.onerror=()=>{playing=false;audioError='Audio isn’t available right now. Please try again.';if(route==='learn')render();};speechSynthesis.speak(phrase);render();
  }
  function finalize(){if(!sampleResult&&state.session?.status==='result_pending')mutate(s=>s.session.status='completed');undoAllowed=false;sampleResult=false;}
  function result(){
    label();const s=state.session;const ratings=sampleResult?[{direction:'right'},{direction:'right'},{direction:'left'}]:(s?.ratings||[]);const known=ratings.filter(r=>r.direction==='right').length,again=ratings.length-known;
    const mode=sampleResult?'today':s?.mode||'today', canNext=!sampleResult&&D.available({...state,category:s.category},mode,today()).length>0;
    app.innerHTML=`<header class="appbar">${logo()}<span class="overline">A LITTLE PROGRESS</span></header><div class="result-content"><div class="finish-art"><div class="finish-stamp"><small>ONE AT A TIME</small><strong>${String(ratings.length).padStart(2,'0')}</strong><small>SIGNS EXPLORED</small></div></div><h2>A little more<br>of Korea, yours.</h2><p>You explored ${ratings.length} sign${ratings.length===1?'':'s'}.</p>${sampleResult?'<p class="sample-note">Preview only · your progress is unchanged.</p>':''}<section class="result-stats"><div class="stat-row"><span>I know this</span><strong>${known}</strong></div><div class="stat-row"><span>Study again</span><strong>${again}</strong></div></section><div class="result-note">${again?`${again} sign${again===1?'':'s'} to revisit tomorrow.`:'Your next reviews are scheduled.'}<br>Familiar signs return later for review.</div>${s?.skipped&&!sampleResult?`<p class="inline-note">${s.skipped} signs were skipped and weren’t counted.</p>`:''}${canNext?`<button class="button block" data-action="next-session">${mode==='practice'?'Practice again':'Next session'} ${icon('arrow')}</button>`:''}<button class="button ${canNext?'outlined ':''}block" data-action="finish">Back to Home ${icon('arrow')}</button><button class="undo-button" data-action="undo" ${undoAllowed&&!sampleResult?'':'disabled'}>${icon('undo')} Undo last swipe</button></div>`;
  }
  function onboarding(){
    const step=state.onboardingStep;
    const dots=`<div class="page-dots" aria-label="Step ${step+1} of 3">${[0,1,2].map(n=>`<span class="${n===step?'active':''}"></span>`).join('')}</div>`;
    app.innerHTML=`<header class="appbar">${step?`<button class="icon-button" data-action="onboard-back" aria-label="Previous step">${icon('left')}</button>`:logo()}<button class="button text" data-action="home" style="min-height:48px">Skip</button></header><div class="onboarding">
    ${step===0?`<span class="overline">WELCOME TO HANNUN</span><h2>Read the signs.<br>Feel a little<br>more at home.</h2><p>For learners who can already read a little Hangul. Discover what everyday Korean signs mean.</p><div class="onboarding-photo"><img src="assets/gimbap.png" alt="A sample Korean neighborhood shop sign."></div>`:
    step===1?`<span class="overline">ONE SIGN AT A TIME</span><h2>Look.<br>Reveal.<br>Swipe.</h2><div class="instruction"><span class="step">01</span><div><strong>Give it a little read.</strong><p>Try reading the highlighted words.</p></div></div><div class="instruction"><span class="step">02</span><div><strong>A little meaning.</strong><p>See the meaning and listen to Korean.</p></div></div><div class="instruction"><span class="step">03</span><div><strong>Your pace. Your choice.</strong><p>Left: Study again. Right: I know this.</p></div></div>`:
    `<span class="overline">YOUR NEXT LITTLE DISCOVERY</span><h2>A little Korean.<br>Whenever<br>you wander.</h2><p>No account needed. Learn at your own pace.</p><div class="choice-card"><strong>Your progress stays here.</strong><p>This design preview stores progress in your browser. No analytics are collected.</p><a href="#" data-action="privacy">Privacy information ${icon('arrow')}</a></div>`}
    <div class="bottom"><button class="button block" data-action="onboard-next">${step===2?'Let’s start':'Continue'} ${icon('arrow')}</button>${dots}</div></div>`;
  }
  function settings(){app.innerHTML=`<header class="appbar"><button class="icon-button" data-action="home" aria-label="Back to Home">${icon('left')}</button><h2 class="settings-title">Settings</h2><span style="width:48px"></span></header><div class="scroll-content">
    <section class="settings-group"><h3>Learning</h3><div class="settings-box"><div class="settings-row"><div>Explanation language<small>More languages are planned.</small></div><strong>English</strong></div><button class="settings-row" data-action="intro"><span>View introduction</span>${icon('arrow')}</button></div></section>
    <section class="settings-group"><h3>Privacy</h3><div class="settings-box"><div class="settings-row"><span>Usage analytics<small>Not collected in this preview.</small></span><strong>Off</strong></div><button class="settings-row" data-action="privacy">Privacy information ${icon('arrow')}</button></div></section>
    <section class="settings-group"><h3>Your progress</h3><div class="settings-box"><button class="settings-row danger" data-action="reset">Reset progress ${icon('undo')}</button></div><p class="settings-footnote">Progress is stored in this browser. Clearing browser data or changing browsers may remove it.</p></section>
    <section class="settings-group"><h3>Content</h3><div class="settings-box"><div class="settings-row"><span>Sample signs<small>Three AI-generated concept photographs.</small></span><strong>v0.1</strong></div><div class="settings-row"><span>Available offline<small>All images are included with this file.</small></span>${icon('leaf')}</div></div></section>
    <section class="settings-group"><h3>Help & about</h3><div class="settings-box"><button class="settings-row" data-action="contact">Contact support ${icon('mail')}</button><div class="settings-row"><span>Hannun design preview</span><strong>0.1</strong></div></div></section></div>`;}
  function privacy(){app.innerHTML=`<header class="appbar"><button class="icon-button" data-action="privacy-back" aria-label="Back">${icon('left')}</button><h2 class="settings-title">Privacy</h2><span style="width:48px"></span></header><div class="scroll-content privacy-copy"><h3>A little learning, on your device.</h3><p>Your sign ratings, review dates, selected category, and unfinished session are stored in this browser’s local storage.</p><h3>No account. No tracking.</h3><p>This prototype sends no usage analytics and asks for no location, camera, microphone, or contact access.</p><h3>Listen to the included audio.</h3><p>Prepared pronunciation files play locally. This app does not send requests or credentials to Typecast. Until a file is prepared, it uses an installed Korean system voice; browser speech services may have their own processing policies. No audio recording is made.</p><h3>Reset your progress.</h3><p>Use Reset progress in Settings to remove your ratings, review schedule, and saved session. Clearing browser storage also removes these records.</p><h3>Reports in this preview.</h3><p>You can copy a card reference, but no reports or emails are sent. A support address will be added before release.</p><h3>About the photographs.</h3><p>The included images are fictional AI-generated examples for design review. They are not photographs of verified real locations.</p></div>`;}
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
    reveal:()=>{revealed=!revealed;stopAudio();render();},listen,undo,leave,report,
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
