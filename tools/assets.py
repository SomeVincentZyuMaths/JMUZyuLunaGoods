"""Verify reviewed assets and build a local submission archive. Requires Python 3.10+."""
from __future__ import annotations
import argparse
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
import re
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
VERSION = "v1.1"
MANIFEST = "11-资产/manifest.json"
BINARY = (".png", ".jpg", ".webp", ".docx", ".pdf")
PRIVATE = re.compile(r"(?i)(^|/)(?:download|runtime|private|outputs|submission|\.local|\.env[^/]*|node_modules|target|\.git|个人定稿|私人记录)(?:/|$)|\.(?:pem|key|dpapi|pfx|zip|docx|pdf|db|bak|zstd|jsonl|log|jar|class|pid|rar|7z)$")
SECRET = re.compile(rb"(?i)(?:oc_sk_|sk-(?:proj-)?|AKIA|gh[pousr]_|github_pat_|xox[baprs]-)[a-z0-9_-]{15,}|-{5}BEGIN [A-Z ]*PRIVATE KEY-{5}|(?:bearer|basic)\s+[a-z0-9_.=-]{24,}|\b[a-z]:[\\/](?:Users|TMP|temp|cache|SSoftwareFiles|Projects|Windows)[\\/]|[/]home[/][^/ ]+[/]")
LAYERS = {"07-代码/":"code","tools/":"code","06-契约/":"oas","04-图谱/":"graph",
          "10-技能/":"skills","11-资产/prompts/":"prompts"}


def require(ok, reason):
    if not ok:
        sys.exit(reason)


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT)


def label(name):
    return next((v for k,v in LAYERS.items() if name.startswith(k)), "support")


def digest(blob):
    return hashlib.sha256(blob).hexdigest()


def data(name, private=False):
    rel = PurePosixPath(name)
    require(name and not rel.is_absolute() and ".." not in rel.parts and "\\" not in name
            and ":" not in name and str(rel)==name, "invalid path")
    path = ROOT/name
    require(path.is_file() and not path.is_symlink() and path.resolve().is_relative_to(ROOT),
            f"missing or linked asset {name}")
    require(private or not PRIVATE.search(name), f"private asset rejected {name}")
    contents = path.read_bytes()
    if not name.endswith(BINARY):
        contents = contents.decode("utf8").replace("\r\n","\n").encode()
    require(not SECRET.search(contents), f"review possible secret or absolute local path in {name}")
    if name.endswith(".docx"):
        with zipfile.ZipFile(io.BytesIO(contents)) as z:
            require(z.testzip() is None and not any(SECRET.search(z.read(k)) for k in z.namelist()),
                    "invalid or sensitive Word document")
    return contents


def names():
    if (ROOT/".git").exists():
        return sorted(n for n in git("ls-files","-z").decode().split("\0") if n and n!=MANIFEST)
    return [entry["path"] for entry in json.loads((ROOT/MANIFEST).read_text("utf8"))["files"]]


def describe(files):
    return {"version":VERSION, "encoding":"UTF-8 text with LF, binary as stored",
            "files":[dict(path=n, layer=label(n), sha256=digest(b), bytes=len(b)) for n,b in sorted(files.items())]}


def encode(obj):
    return (json.dumps(obj,ensure_ascii=False,indent=2)+"\n").encode()


def assemble(files):
    """Build only from reviewed Git files plus an explicit set of local materials."""
    require((ROOT/".git").exists() and not git("status","--porcelain","--untracked-files=no").strip(),
            "commit the reviewed project before making a local bundle")
    folder=ROOT/"outputs"/("交付版-"+VERSION)
    require(folder.is_dir() and folder.resolve().is_relative_to(ROOT) and not folder.is_symlink(), "invalid local folder")
    docs=list(folder.glob("*-进销存论文.docx"))
    require(len(docs)==1, "expected one named paper")
    stem=docs[0].stem
    match=re.fullmatch(r"([0-9]{6,24})-([^\s.\\/:*?\"<>|_-]{1,40})-进销存论文",stem)
    require(match,"check paper filename")
    prefix="_".join(match.groups())+"_进销存项目"
    base=folder.relative_to(ROOT).as_posix()+"/"
    additions={
        "outputs/论文版本/讨论稿-v1.md":"12-论文/历史/讨论稿-v1.md",
        "outputs/AI模拟评审/证据/运行摘录.txt":"13-过程/模拟评审/基线观察.txt",
    }
    for ext in (".docx",".pdf"):
        additions[base+stem+ext]="12-论文/"+stem+ext
        additions[base+"架构决策记录"+ext]="02-决策/架构决策记录"+ext
        additions["outputs/进销存论文-讨论稿-v2"+ext]="12-论文/历史/讨论稿-v2"+ext
    for png in ("R11-before.png","R11-after.png","R12-error.png","R12-ledger.png"):
        additions["outputs/AI模拟评审/证据/"+png]="13-过程/模拟评审/修订前/"+png
    for png in ("count-rejected.png","batch-restored.png"):
        additions[base+"复测证据/"+png]="13-过程/模拟评审/修订后/"+png
    for local,archived in additions.items():
        files[archived]=data(local,private=True)
    history=git("log","--date=short","--pretty=format:%h %ad %s","HEAD").decode()
    head=git("rev-parse","HEAD").decode().strip()
    tag=git("rev-parse","v1.0^{}").decode().strip()
    require(not SECRET.search(history.encode()), "sensitive history")
    files["13-过程/Git版本记录.txt"]=(VERSION+" 工程基线\nHEAD "+head+"\nv1.0 "+tag+"\n\n"+history+"\n").encode()
    review="13-过程/review-log.md"
    if (folder/"review-log.md").is_file():
        files[review]=data(base+"review-log.md",private=True)
        files[MANIFEST]=encode(describe({n:files[n] for n in names()}))
    else:
        files[MANIFEST]=data(MANIFEST)
    files["11-资产/bundle.json"]=encode(describe(files))
    buffer=io.BytesIO()
    with zipfile.ZipFile(buffer,"w",zipfile.ZIP_DEFLATED,compresslevel=7) as z:
        for name,raw in sorted(files.items()):
            z.writestr(prefix+"/"+name,raw)
    with zipfile.ZipFile(buffer) as z:
        require(z.testzip() is None and len(z.namelist())==len(files) and
                all(z.read(prefix+"/"+n)==b for n,b in files.items()), "zip integrity failure")
    target=folder/(prefix+".zip")
    if target.exists():
        from datetime import datetime
        sub=folder/datetime.now().strftime("更新-%Y%m%d-%H%M%S")
        sub.mkdir()
        target=sub/target.name
    with target.open("xb") as out:
        out.write(buffer.getvalue())
    print(target.relative_to(ROOT),len(files),"entries",digest(buffer.getvalue()))


def main():
    parser=argparse.ArgumentParser()
    group=parser.add_mutually_exclusive_group()
    group.add_argument("--write",action="store_true")
    group.add_argument("--bundle",action="store_true")
    args=parser.parse_args()
    files = {n:data(n) for n in names()}
    require(set(LAYERS.values()) <= {label(n) for n in files}, "missing asset layer")
    expected=encode(describe(files))
    if args.write:
        require((ROOT/".git").exists(), "refresh only from a Git checkout")
        (ROOT/MANIFEST).write_bytes(expected)
    else:
        require(data(MANIFEST)==expected, "asset manifest mismatch, review changes and run tools/assets.py --write")
    print(VERSION, len(files), "project assets match")
    if args.bundle:
        assemble(files)


if __name__=="__main__":
    main()
