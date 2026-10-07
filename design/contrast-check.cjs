const fs=require('node:fs');
const assert=require('node:assert/strict');
const css=fs.readFileSync(require('node:path').join(__dirname,'styles.css'),'utf8');
const parse=s=>Object.fromEntries([...s.matchAll(/--([\w-]+)\s*:\s*(#[0-9a-f]{6})\b/gi)].map(m=>[m[1],m[2]]));
const base=parse(css.match(/:root\s*\{([\s\S]*?)\}/)[1]);
const ink={...base,...parse(css.match(/:root\[data-theme="ink"\]\s*\{([\s\S]*?)\}/)[1])};
function l(hex){const rgb=hex.slice(1).match(/../g).map(h=>parseInt(h,16)/255).map(c=>c<=.04045?c/12.92:((c+.055)/1.055)**2.4);return rgb[0]*.2126+rgb[1]*.7152+rgb[2]*.0722;}
function contrast(a,b){const x=l(a),y=l(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
const pairs=[['primary','on-primary'],['secondary','on-secondary'],['error','on-error'],['warning','on-warning'],['info','on-info'],['success','on-success'],['surface','on-surface'],['background','on-surface'],['background','muted'],['surface','muted'],['action-disabled','disabled'],['primary-light','primary-dark'],['secondary-light','secondary-dark'],['error-light','error-dark'],['warning-light','warning-dark'],['info-light','info-dark'],['success-light','success-dark']];
for(const [theme,tokens] of [['forest',base],['ink',ink]]){for(const [fill,text] of pairs){const ratio=contrast(tokens[fill],tokens[text]);assert.ok(ratio>=4.5,`${theme} ${fill}/${text}: ${ratio.toFixed(2)} < 4.5`);}assert.ok(contrast(tokens.outline,tokens.surface)>=3,'outline contrast');console.log(`PASS ${theme}: ${pairs.length} text pairs ≥4.5:1; interactive outline ≥3:1.`);}
