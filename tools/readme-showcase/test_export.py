import tempfile
import unittest
import json
from unittest.mock import patch
from pathlib import Path
from PIL import Image, ImageDraw
from export import validate, encode, replace_file, verify_gallery


class CaptureValidationTests(unittest.TestCase):
    def test_partial_camera_matrix_is_not_a_complete_gallery(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory)
            (root/"captures.json").write_text(json.dumps({"captures":[]}))
            (root/"README.md").write_text("")
            with self.assertRaisesRegex(ValueError,"every sequence"):
                verify_gallery(root,root/"README.md")

    def test_transient_reader_lock_does_not_leave_partial_media(self):
        with tempfile.TemporaryDirectory() as directory:
            source=Path(directory)/"temporary.gif";destination=Path(directory)/"final.gif"
            source.write_bytes(b"complete");destination.write_bytes(b"old")
            original=Path.replace;attempts=[]
            def locked(path,target):
                attempts.append(1)
                if len(attempts)<3: raise PermissionError("reader lock")
                return original(path,target)
            with patch.object(Path,"replace",locked),patch("export.time.sleep"):
                replace_file(source,destination)
            self.assertEqual(destination.read_bytes(),b"complete")
            self.assertEqual(len(attempts),3)

    def test_missing_action_and_target_hit_cannot_be_published(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            with self.assertRaisesRegex(ValueError,"action did not occur"):
                validate({"shot":"slide","view":"auto","actions":["NONE"]},root)
            for i in range(20): Image.new("RGB",(32,18),(i*10,40,80)).save(root/f"{i:05d}.png")
            take={"shot":"flying-kick","view":"auto","actions":["FLYING_KICK","SLIDE"],"frames":20,"frameTicks":list(range(20))}
            with self.assertRaisesRegex(ValueError,"not hit"): validate(take,root)
            take["targetHealth"]=18
            self.assertEqual(len(validate(take,root)),20)

    def test_encoder_preserves_frame_timing_and_dimensions(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory)
            frames=[]
            for i in range(20):
                path=root/f"{i:05d}.png"
                Image.new("RGB",(32,18),(i*10,40,80)).save(path)
                frames.append(path)
            encode(frames,list(range(0,40,2)),root/"take.gif")
            with Image.open(root/"take.gif") as image:
                self.assertEqual(image.n_frames,20)
                self.assertEqual(image.size,(512,288))
                self.assertEqual(image.info["duration"],100)

    def test_delta_frames_preserve_background_and_moving_subject(self):
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory);frames=[]
            for i in range(20):
                image=Image.new("RGB",(64,36),(20,40,200))
                ImageDraw.Draw(image).rectangle((i*2,5,i*2+4,12),fill=(250,20,30))
                path=root/f"{i:05d}.png";image.save(path);frames.append(path)
            encode(frames,list(range(0,40,2)),root/"take.gif")
            with Image.open(root/"take.gif") as gif:
                for i in range(gif.n_frames):
                    gif.seek(i);image=gif.convert("RGB")
                    self.assertEqual(image.getpixel((511,287)),(20,40,200))
                    actual=image.getpixel((i*16+16,64))
                    self.assertTrue(all(abs(a-b)<=12 for a,b in zip(actual,(250,20,30))))


if __name__ == "__main__": unittest.main()
