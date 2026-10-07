import { clientFor,config,generatePack,verifyVoice } from './integration.mjs';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

function failure(error){
  const status=error.statusCode||error.status;
  const messages={401:'API 인증에 실패했습니다. 현재 Typecast API 키를 확인하세요.',402:'API 크레딧이 부족합니다.',403:'키 유형·API 계정 상태·접근 권한을 확인하세요.',404:'음성 또는 모델을 찾을 수 없습니다.',422:'요청 값이 API 규격과 맞지 않습니다.',429:'요청 제한에 도달했습니다. 잠시 후 수동으로 재실행하세요.'};
  const local={MISSING_API_KEY:'TYPECAST_API_KEY를 로컬 환경 변수 또는 비추적 .env 파일에 설정하세요.',INVALID_VOICE_ID:'TYPECAST_VOICE_ID 또는 --voice 값에 선택한 tc_/uc_ 음성 ID를 설정하세요.',UNSUPPORTED_MODEL:'선택한 음성이 ssfm-v30을 지원하지 않습니다.',INVALID_AUDIO:'API 응답이 유효한 WAV 파일이 아닙니다. 기존 음성 맵은 유지됩니다.'};
  console.error(local[error.message]||messages[status]||'Typecast 작업에 실패했습니다. 네트워크·API 계정 상태를 확인하세요. 인증키와 원시 응답은 출력하지 않았습니다.');
  process.exitCode=1;
}
async function main(){
  const [command,...args]=process.argv.slice(2);
  if(!['recommend','generate'].includes(command)){console.log('Usage: node tools/typecast/cli.mjs recommend ["voice description"]\n       node tools/typecast/cli.mjs generate [--voice tc_ID]');return;}
  const client=clientFor(process.env.TYPECAST_API_KEY);
  if(command==='recommend'){
    const recommendations=await client.recommendVoices(args.join(' ')||config.voiceQuery,3);
    for(const candidate of recommendations){
      const voice=await client.getVoiceV3(candidate.voice_id);
      try{verifyVoice(voice);}catch(_){continue;}
      console.log(JSON.stringify({voice_id:voice.voice_id,name:voice.voice_name,gender:voice.gender,age:voice.age,use_cases:voice.use_cases,preview_url:voice.preview_url}));
    }
    console.log('메타데이터만으로 한국어 발음을 보장할 수 없습니다. 미리듣기로 확인한 voice_id를 설정한 뒤 generate를 실행하세요.');return;
  }
  const index=args.indexOf('--voice'),voiceId=index>=0?args[index+1]:process.env.TYPECAST_VOICE_ID;
  if(!voiceId)throw new Error('INVALID_VOICE_ID');
  const records=await generatePack(client,voiceId);
  console.log(`Typecast 한국어 음성 ${records.length}장 준비 완료. API 키는 브라우저에 포함하지 않습니다.`);
  const build=spawnSync(process.execPath,[fileURLToPath(new URL('../../design/build-standalone.cjs',import.meta.url))],{stdio:'inherit'});
  if(build.status!==0)process.exitCode=build.status||1;
}
main().catch(failure);
