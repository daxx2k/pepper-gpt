"""Rebuild the restored integration's GPT-Live helpers in a PRIVATE build folder.

Requires an existing complete integration build (helper.jar, smali/, recovery.apk,
AndroidManifest.xml), Android SDK/Gradle cached dependencies, and the existing
apktool DecodeDex.java / Assemble.java utilities. Never builds the incomplete
Gradle app over the full robot integration. Does not install or publish anything.
"""
from pathlib import Path
import argparse
import os
import shutil
import subprocess
import zipfile
import re

ROOT=Path(__file__).resolve().parents[1]
PREFIXES=('RealtimeLab','LiveConversation','LiveTimeline','LiveProtocol','LiveFeatureRouter','LiveIdlePolicy','LiveSettings','LiveModuleCommands','LiveModuleWatch','LiveBackend','ModelSettings','AudioEcho','WebSearchProtocol','WebSources','LiveBackendTools')


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--baseline-dir',type=Path,required=True)
    p.add_argument('--output-dir',type=Path,required=True)
    p.add_argument('--dex-tools',type=Path,required=True,help='Folder containing apktool.jar and DecodeDex.java')
    p.add_argument('--version',default='2.9.0')
    p.add_argument('--version-code',type=int,default=112)
    p.add_argument('--sdk',type=Path,default=Path(os.environ['LOCALAPPDATA'])/'Android/Sdk')
    args=p.parse_args()
    base=args.baseline_dir.resolve();out=args.output_dir.resolve();dex=args.dex_tools.resolve()
    if out.is_relative_to(ROOT) or out==base:raise ValueError('Use a separate private output directory outside the source tree')
    if out.exists() and any(out.iterdir()):raise ValueError('Output directory must be empty; existing recovery material is never overwritten')
    for name in ('helper.jar','recovery.apk','AndroidManifest.xml','Assemble.java','smali'):
        if not (base/name).exists():raise ValueError('Incomplete integration baseline: '+name)
    out.mkdir(parents=True,exist_ok=True)
    # Adapt the established private helper build, keeping the original dependency/stub setup.
    source=(base/'build.py').read_text(encoding='utf-8')
    source=re.sub(r'^source=Path\(.*$', lambda _: 'source=Path('+repr(str(ROOT/'tools/stable-voice'))+')',source,flags=re.M)
    source=source.replace("sdk=Path(os.environ['LOCALAPPDATA'])/'Android/Sdk'",'sdk=Path('+repr(str(args.sdk.resolve()))+')')
    # The baseline may have a Kotlin compilation stage. Unchanged compiled helpers
    # are dependencies only; do not replace their APK classes.
    start=source.find('kotlin=source.parent.parent')
    if start<0:start=source.index("run('javac','-encoding','UTF-8'",source.index("classes=w/'classes'"))
    end=source.index("run('jar','cf'",start)
    compile_step="""run('javac','-encoding','UTF-8','-source','8','-target','8','-cp',deps_str+';'+str(stubs)+';'+BASE_HELPER,'-d',classes,
 source.parent.parent/'Android/PepperGPT/app/src/main/java/com/softbankrobotics/pepper/pepperGPT/ModelSettings.java',
 *(source/(n+'.java') for n in ['LiveBackendTools','WebSearchProtocol','LiveIdlePolicy','LiveSettings','LiveTimeline','LiveProtocol','LiveFeatureRouter','LiveConversation','LiveBackend','RealtimeLab']))
""".replace('BASE_HELPER',repr(str(base/'helper.jar')))
    source=source[:start]+compile_step+source[end:]
    source=re.sub(r'^prefixes=.*$', 'prefixes='+repr(PREFIXES),source,flags=re.M)
    source=source.replace("w.parent/'vision-memory'/'apktool.jar'",repr(str(dex/'apktool.jar')))
    source=source.replace("w.parent/'vision-memory'/'DecodeDex.java'",repr(str(dex/'DecodeDex.java')))
    source=source.replace("'--min-api','23','--lib',android,'--output'", "'--min-api','23','--lib',android,*[arg for dep in deps[1:] for arg in ('--classpath',dep)],'--output'")
    # Preserve all original resource/persona data from the recovery container.
    source=re.sub(r"  elif entry.filename == 'res/raw/personas.json':\n   out.writestr\(entry, \(w/'personas.json'\).read_bytes\(\)\)\n",'',source)
    for name in ('recovery.apk','AndroidManifest.xml','Assemble.java'):shutil.copy2(base/name,out/name)
    shutil.copytree(base/'smali',out/'smali')
    metadata=subprocess.check_output([str(args.sdk/'build-tools/30.0.3/aapt.exe'),'dump','badging',str(base/'recovery.apk')],text=True,encoding='utf-8',errors='replace')
    old_name=re.search(r"versionName='([^']+)'",metadata).group(1)
    old_code=int(re.search(r"versionCode='([0-9]+)'",metadata).group(1))
    if args.version_code>old_code:
        subprocess.run(['python',str(ROOT/'tools/release/bump-integration-version.py'),str(out/'AndroidManifest.xml'),old_name,args.version,str(old_code),str(args.version_code)],check=True)
    elif args.version!=old_name or args.version_code!=old_code:
        raise ValueError('Choose a higher versionCode for the new version')
    config=out/'smali/com/softbankrobotics/pepper/pepperGPT/BuildConfig.smali'
    if config.exists():
        value=config.read_text(encoding='utf-8')
        value=re.sub(r'(?m)^(\.field public static final VERSION_CODE:I = ).*$',lambda m:m[1]+hex(args.version_code),value)
        value=re.sub(r'(?m)^(\.field public static final VERSION_NAME:Ljava/lang/String; = ).*$',lambda m:m[1]+'"'+args.version+'"',value)
        config.write_text(value,encoding='utf-8')
    (out/'build.py').write_text(source,encoding='utf-8')
    subprocess.run(['python',str(out/'build.py')],check=True)
    with zipfile.ZipFile(base/'recovery.apk') as original,zipfile.ZipFile(out/'tracking.apk') as built:
        for name in original.namelist():
            if name not in ('classes3.dex','AndroidManifest.xml') and not name.startswith('META-INF/'):
                if original.read(name)!=built.read(name):raise ValueError('Unexpected changed APK entry: '+name)
    print('Private update built and resource preservation verified. No installation performed.')

if __name__=='__main__':main()
