"""Validate real-game capture evidence and encode README GIFs with Pillow."""

import argparse
import hashlib
import json
import re
import time
from pathlib import Path
from PIL import Image, ImageChops

REQUIRED = {
    "crouch-walk": {"CROUCH"}, "slide": {"SLIDE"}, "bullet-jump": {"BULLET"}, "double-jump": {"AIR"},
    "roll-forward": {"ROLL"}, "roll-left": {"ROLL"}, "roll-right": {"ROLL"}, "roll-back": {"ROLL"},
    "aim-glide": {"GLIDE"}, "glide-bow": {"GLIDE"}, "wall-latch": {"WALL_LATCH"}, "wall-dash": {"WALL"},
    "flying-kick": {"FLYING_KICK", "SLIDE"}, "combo-flow": {"SLIDE", "BULLET", "ROLL", "GLIDE"},
    "combo-wall": {"BULLET", "WALL_LATCH", "WALL", "GLIDE"},
}
VIEWS = {"auto": "NFP FREE VIEW", "fixed": "NFP FIXED VIEW", "cinematic": "CINEMATIC CAMERA"}


def replace_file(source, destination):
    # Windows thumbnail/indexing readers can briefly hold an otherwise writable media file.
    for attempt in range(20):
        try:
            source.replace(destination)
            return
        except PermissionError:
            if attempt == 19: raise
            time.sleep(.1)


def verify_gallery(directory, readme):
    manifest=json.loads((directory/"captures.json").read_text())
    expected={f"{shot}-{view}.gif" for shot in REQUIRED for view in VIEWS}
    entries=manifest["captures"]
    if len(entries)!=len(expected) or {row["file"] for row in entries}!=expected:
        raise ValueError("Gallery must contain every sequence in every camera view")
    if {path.name for path in directory.glob("*.gif")}!=expected:
        raise ValueError("GIF file set differs from the capture manifest")
    references=set()
    for src in re.findall(r'<img\s[^>]*src="([^"]+)"',readme.read_text(encoding="utf-8")):
        source=(readme.parent/src).resolve()
        if source.parent==directory.resolve(): references.add(source.name)
    if references!=expected: raise ValueError("README gallery references are incomplete")
    for entry in entries:
        if REQUIRED[entry["shot"]]-set(entry["actions"]): raise ValueError("Unverified movement state")
        if entry["shot"]=="flying-kick" and entry.get("targetHealth",20)>=20: raise ValueError("Missing kick hit")
        file=directory/entry["file"]
        if hashlib.sha256(file.read_bytes()).hexdigest()!=entry["sha256"]: raise ValueError("GIF hash mismatch")
        with Image.open(file) as image:
            if image.size!=(512,288) or image.n_frames!=entry["encoding"]["frames"]: raise ValueError("GIF structure mismatch")
            duration=0
            for index in range(image.n_frames):
                image.seek(index);duration+=image.info["duration"]
            if duration!=entry["encoding"]["duration_ms"]: raise ValueError("GIF timing mismatch")
    skin=directory/manifest["skin"]["file"]
    if hashlib.sha256(skin.read_bytes()).hexdigest()!=manifest["skin"]["sha256"]: raise ValueError("Skin hash mismatch")
    return {"sequences":len(REQUIRED),"views":len(VIEWS),"gifs":len(entries),"bytes":sum(row["bytes"] for row in entries)}


def validate(take, directory):
    shot, view = take["shot"], take["view"]
    if shot not in REQUIRED or view not in VIEWS:
        raise ValueError("Unknown shot or camera")
    missing = REQUIRED[shot] - set(take["actions"])
    if missing:
        raise ValueError(f"{shot}/{view}: action did not occur: {sorted(missing)}")
    frames = sorted(directory.glob("[0-9][0-9][0-9][0-9][0-9].png"))
    ticks = take["frameTicks"]
    if len(frames) < 20 or len(frames) != take["frames"] or len(ticks) != len(frames):
        raise ValueError(f"{shot}/{view}: incomplete capture")
    if any(b <= a for a, b in zip(ticks, ticks[1:])):
        raise ValueError("Frame ticks must increase")
    if shot == "flying-kick" and take.get("targetHealth", 20) >= 20:
        raise ValueError("Flying-kick target was not hit")
    return frames


def encode(frames, ticks, output):
    selected=[]
    bucket=-1
    for index,tick in enumerate(ticks):
        current_bucket=(tick-ticks[0])*15//20
        if current_bucket != bucket:
            selected.append(index);bucket=current_bucket
    if selected[-1] != len(frames)-1: selected.append(len(frames)-1)
    frames=[frames[index] for index in selected]
    ticks=[ticks[index] for index in selected]
    images = []
    for path in frames:
        with Image.open(path) as image:
            images.append(image.convert("RGB").resize((512,288), Image.Resampling.LANCZOS))
    # One palette per take prevents texture colours from flashing between frames.
    swatches = Image.new("RGB",(128*8,72*((len(images)+7)//8)))
    for i, source in enumerate(images):
        swatches.paste(source.resize((128,72)),(128*(i%8),72*(i//8)))
    palette = swatches.quantize(colors=96, method=Image.Quantize.MEDIANCUT)
    quantized = [image.quantize(palette=palette, dither=Image.Dither.NONE) for image in images]
    deltas = [quantized[0]]
    previous=quantized[0]
    for source in quantized[1:]:
        current=source.copy()
        red,green,blue=ImageChops.difference(previous.convert("RGB"),current.convert("RGB")).split()
        near=ImageChops.lighter(ImageChops.lighter(red,green),blue).point(lambda value:255 if value<=6 else 0)
        current.paste(previous,mask=near)
        previous_indices = Image.frombytes("L",previous.size,previous.tobytes())
        current_indices = Image.frombytes("L",current.size,current.tobytes())
        unchanged = ImageChops.difference(previous_indices,current_indices).point(lambda value: 255 if value == 0 else 0)
        delta = current.copy()
        delta.paste(255,mask=unchanged)
        deltas.append(delta)
        previous=current
    duration = [max(20,(b-a)*50) for a,b in zip(ticks,ticks[1:]+[ticks[-1]+1])]
    temporary = output.with_suffix(".tmp.gif")
    deltas[0].save(temporary, save_all=True, append_images=deltas[1:], loop=0, duration=duration,
                   optimize=False, disposal=1, transparency=255)
    with Image.open(temporary) as check:
        if check.n_frames < 12 or check.size != (512,288):
            raise ValueError("Encoded GIF is incomplete")
        encoded_frames=check.n_frames
    replace_file(temporary,output)
    return {"width":512,"height":288,"frames":encoded_frames,"duration_ms":sum(duration),"max_fps":15,"palette_colors":96,"temporal_color_tolerance":6}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--capture",type=Path)
    parser.add_argument("--output",type=Path,required=True)
    parser.add_argument("--only",action="append")
    parser.add_argument("--verify-gallery",type=Path,metavar="README")
    options = parser.parse_args()
    if options.verify_gallery:
        print(json.dumps(verify_gallery(options.output,options.verify_gallery)));return
    if options.capture is None: parser.error("Export requires --capture")
    takes = json.loads((options.capture / "takes.json").read_text())
    options.output.mkdir(parents=True,exist_ok=True)
    manifest_file = options.output / "captures.json"
    manifest = json.loads(manifest_file.read_text()) if manifest_file.exists() else {
        "skin": {"name":"Delphinium (Alex)","author":"Yagen","file":"delphinium-alex.png"},
        "game":"Minecraft Java 1.21.1", "loader":"NeoForge 21.1.235", "captures":[]}
    manifest["skin"]["sha256"]=hashlib.sha256((options.output/manifest["skin"]["file"]).read_bytes()).hexdigest()
    for take in takes:
        if options.only and take["shot"] not in options.only: continue
        frames = validate(take,options.capture / take["shot"] / take["view"])
        filename = f"{take['shot']}-{take['view']}.gif"
        output = options.output / filename
        encoding=encode(frames,take["frameTicks"],output)
        entry = {**take,"file":filename,"capture_run":options.capture.name,"encoding":encoding,"sha256":hashlib.sha256(output.read_bytes()).hexdigest(),"bytes":output.stat().st_size}
        manifest["captures"] = [row for row in manifest["captures"] if row["file"] != filename] + [entry]
        manifest_file.write_text(json.dumps(manifest,indent=2)+"\n")
        print(filename,output.stat().st_size,flush=True)


if __name__ == "__main__": main()
