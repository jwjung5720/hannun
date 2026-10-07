import test from 'node:test';
import assert from 'node:assert/strict';
import { clientFor,requestFor,config,cards,validateWav,signature,verifyVoice } from './integration.mjs';

test('SDK sends persistent api-page/codex attribution; Korean request and bytes are preserved',async()=>{
  const original=globalThis.fetch;let received;
  globalThis.fetch=async(url,options)=>{received={url,options};return new Response(wav(),{headers:{'content-type':'audio/wav'}});};
  try{
    const client=clientFor('test-key-not-a-real-secret');
    const response=await client.textToSpeech(requestFor(cards[0],'tc_test_voice'));
    assert.equal(received.url,'https://api.typecast.ai/v1/text-to-speech');
    assert.match(received.options.headers['User-Agent'],/typecast-js\//);
    assert.match(received.options.headers['User-Agent'],/typecast-integration\/1 \(source=api-page; generated_by=codex\)/);
    assert.equal(received.options.headers['X-API-KEY'],'test-key-not-a-real-secret');
    const body=JSON.parse(received.options.body);assert.equal(body.text,'화장실');assert.equal(body.language,'kor');assert.equal(body.model,'ssfm-v30');assert.equal(body.output.audio_format,'wav');assert.equal(body.output.audio_tempo,.85);
    assert.equal(validateWav(response.audioData).length,46);
  }finally{globalThis.fetch=original;}
});
test('missing key, invalid voice, unsupported model, and corrupt audio fail early',()=>{
  assert.throws(()=>clientFor(''),/MISSING_API_KEY/);
  assert.throws(()=>requestFor(cards[0],'../unsafe'),/INVALID_VOICE_ID/);
  assert.throws(()=>verifyVoice({models:[{version:'ssfm-v21'}]}),/UNSUPPORTED_MODEL/);
  assert.throws(()=>validateWav(Buffer.from('not audio')),/INVALID_AUDIO/);
  assert.equal(config.attribution.source,'api-page');assert.equal(config.attribution.generatedBy,'codex');
  assert.notEqual(signature(requestFor(cards[0],'tc_a')),signature(requestFor(cards[0],'tc_b')));
});
test('SDK errors preserve status for sanitized CLI reporting',async()=>{
  const original=globalThis.fetch;globalThis.fetch=async()=>new Response(JSON.stringify({message:'test only'}),{status:402,headers:{'content-type':'application/json'}});
  try{await assert.rejects(()=>clientFor('test-key').textToSpeech(requestFor(cards[0],'tc_test')),error=>(error.statusCode||error.status)===402);}finally{globalThis.fetch=original;}
});
function wav(){const b=Buffer.alloc(46);b.write('RIFF');b.writeUInt32LE(38,4);b.write('WAVEfmt ',8);b.writeUInt32LE(16,16);b.writeUInt16LE(1,20);b.writeUInt16LE(1,22);b.writeUInt32LE(44100,24);b.writeUInt32LE(88200,28);b.writeUInt16LE(2,32);b.writeUInt16LE(16,34);b.write('data',36);b.writeUInt32LE(2,40);return b;}
