# Generate missing Korean pronunciation assets once, using installed Windows SAPI.
# No network requests or API credentials. Existing Typecast recordings are reused.
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Speech
$workspace=Split-Path $PSScriptRoot -Parent
$cards=node -e "console.log(JSON.stringify(require('./design/domain.js').cards))" | ConvertFrom-Json
$synth=New-Object System.Speech.Synthesis.SpeechSynthesizer
$synth.SelectVoice('Microsoft Heami Desktop');$synth.Rate=-2
try {
 foreach($card in $cards){
  if($card.id -in @('pharmacy','exit')){continue}
  $file=Join-Path $workspace "design/assets/audio/$($card.id)-sapi.wav"
  if(Test-Path -LiteralPath $file){continue}
  $synth.SetOutputToWaveFile($file);$synth.Speak($card.text);$synth.SetOutputToNull()
 }
} finally {$synth.Dispose()}
node tools/prepare-offline-audio.cjs
