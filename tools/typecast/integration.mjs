import fs from 'node:fs/promises';
import path from 'node:path';
import { createHash } from 'node:crypto';
import { fileURLToPath } from 'node:url';
import { createRequire } from 'node:module';
import { TypecastClient } from '@neosapience/typecast-js';

const require=createRequire(import.meta.url);
export const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'../..');
export const config=JSON.parse(await fs.readFile(new URL('./config.json',import.meta.url),'utf8'));
export const cards=require('../../design/domain.js').cards;

export function clientFor(apiKey){
  if(!apiKey?.trim())throw new Error('MISSING_API_KEY');
  // Keep onboarding attribution in persistent config. The SDK owns User-Agent.
  return new TypecastClient({apiKey:apiKey.trim(),baseHost:'https://api.typecast.ai',source:config.attribution.source,generatedBy:config.attribution.generatedBy});
}
export function requestFor(card,voiceId){
  if(!/^(tc|uc)_[a-zA-Z0-9_-]+$/.test(voiceId||''))throw new Error('INVALID_VOICE_ID');
  return {text:card.text,voice_id:voiceId,model:config.model,language:config.language,prompt:config.prompt,output:config.output};
}
export const digest=buffer=>createHash('sha256').update(buffer).digest('hex');
export const signature=request=>digest(JSON.stringify(request));
export function validateWav(bytes){
  const buffer=Buffer.from(bytes);
  if(buffer.length<44||buffer.toString('ascii',0,4)!=='RIFF'||buffer.toString('ascii',8,12)!=='WAVE')throw new Error('INVALID_AUDIO');
  return buffer;
}
export function verifyVoice(voice){
  if(!voice?.models?.some(m=>m.version===config.model))throw new Error('UNSUPPORTED_MODEL');
  return voice;
}
export async function generatePack(client,voiceId){
  const voice=verifyVoice(await client.getVoiceV3(voiceId));
  const directory=path.join(root,'design/assets/audio');
  const staged=path.join(root,'.tmp','typecast-'+crypto.randomUUID());
  await fs.mkdir(directory,{recursive:true});await fs.mkdir(staged,{recursive:true});
  const records=[];
  for(const card of cards){
    const request=requestFor(card,voiceId),hash=signature(request),filename=`${card.id}-${hash.slice(0,16)}.wav`,final=path.join(directory,filename);
    let bytes=null;
    try{
      const previous=JSON.parse(await fs.readFile(path.join(directory,'manifest.json'),'utf8'));
      const record=previous.cards?.find(r=>r.id===card.id&&r.signature===hash);
      if(record){const candidate=validateWav(await fs.readFile(final));if(digest(candidate)===record.sha256)bytes=candidate;}
    }catch(_){ /* Missing or invalid cached assets are generated again. */ }
    if(!bytes){
      // No automatic retries: a failed response may already have consumed credits.
      const audio=await client.textToSpeech(request);
      bytes=validateWav(audio.audioData);
      await fs.writeFile(path.join(staged,filename),bytes);
    }
    records.push({id:card.id,text:card.text,file:`assets/audio/${filename}`,signature:hash,sha256:digest(bytes)});
  }
  // Publish the frontend map only after every card has succeeded.
  for(const record of records){const name=path.basename(record.file);try{await fs.rename(path.join(staged,name),path.join(directory,name));}catch(error){if(error.code!=='ENOENT')throw error;}}
  const manifest={provider:'Typecast',...config.attribution,generated_by:config.attribution.generatedBy,voice_id:voiceId,voice_name:voice.voice_name,model:config.model,language:config.language,prompt:config.prompt,output:config.output,cards:records};
  const map=Object.fromEntries(records.map(r=>[r.id,{src:r.file,provider:'Typecast'}]));
  await fs.writeFile(path.join(staged,'manifest.json'),JSON.stringify(manifest,null,2)+'\n');
  await fs.rename(path.join(staged,'manifest.json'),path.join(directory,'manifest.json'));
  await fs.writeFile(path.join(staged,'audio-manifest.js'),`/* Generated Typecast assets. source=api-page; generated_by=codex. */\nwindow.HANNUN_AUDIO = ${JSON.stringify(map,null,2)};\n`);
  await fs.rename(path.join(staged,'audio-manifest.js'),path.join(root,'design/audio-manifest.js'));
  return records;
}
