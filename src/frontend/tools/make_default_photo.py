"""회원 기본 사진(사람 실루엣) PNG 를 만든다. 사진을 올리지 않은 회원의 TB_BOARD_USER.PHOTO 에 들어간다.

사용법 (src/frontend 폴더에서 실행, Pillow 필요: pip install pillow)
    python tools/make_default_photo.py                    # → 아래 두 곳에 같은 파일을 쓴다.
    python tools/make_default_photo.py preview.png        # 지정한 한 곳에만 쓴다.

- 증명 사진 비율(3:4)의 300 x 400 px, 연회색 배경에 회색 실루엣(머리·목·어깨)만 그린다.
- 4배로 크게 그린 뒤 줄여 가장자리를 부드럽게 하고, 32색 팔레트 PNG 로 저장해 3KB 안팎으로 작게 만든다.
  (가입할 때마다 이 파일이 BLOB 으로 한 행씩 저장되므로 작을수록 좋다)
- 서버(가입·기본 사진으로 되돌리기)와 화면(가입 화면 미리보기)이 같은 그림을 써야 하므로 두 곳에 함께 쓴다.
  파일을 바꾸면 기존 회원의 사진은 그대로이고, 새로 가입하거나 기본 사진으로 되돌린 회원부터 새 그림이 들어간다.
"""
import sys
from PIL import Image, ImageDraw

OUTS = sys.argv[1:] or [
    '../main/resources/image/default-photo.png',       # 서버 : UserPhotoSupport.DEFAULT_PHOTO
    'src/assets/images/default-photo.png',             # 화면 : components/UserPhoto.tsx
]
W, H = 300, 400             # 출력 크기 (증명 사진 3:4)
SS = 4                      # 슈퍼샘플링 배율
BG = (229, 231, 235)        # 배경 (연회색)
FG = (156, 163, 175)        # 실루엣


def px(value):
    """출력 좌표(px)를 슈퍼샘플링 좌표로 바꾼다."""
    return value * SS


img = Image.new('RGB', (px(W), px(H)), BG)
draw = ImageDraw.Draw(img)
cx = px(W // 2)

# 머리 : 지름 132px 원
r, cy = px(66), px(150)
draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=FG)
# 목 : 아래로 조금 넓어지는 사다리꼴
draw.polygon([(cx - px(34), cy + px(30)), (cx + px(34), cy + px(30)),
              (cx + px(42), px(250)), (cx - px(42), px(250))], fill=FG)
# 어깨·상반신 : 모서리를 크게 둥글린 사각형 (아래는 그림 밖으로 잘린다)
draw.rounded_rectangle([cx - px(136), px(238), cx + px(136), px(H + 120)], radius=px(104), fill=FG)

img = img.resize((W, H), Image.LANCZOS).quantize(colors=32, method=Image.MEDIANCUT)
for out in OUTS:
    img.save(out, optimize=True)
    print(out)
