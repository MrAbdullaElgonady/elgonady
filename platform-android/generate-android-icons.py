import os
import sys
from PIL import Image, ImageDraw

def generate_icons():
    logo_path = os.path.join(os.path.dirname(__file__), '..', 'public', 'logo.png')
    res_dir = os.path.join(os.path.dirname(__file__), '..', 'android', 'app', 'src', 'main', 'res')
    
    if not os.path.exists(logo_path):
        print(f"Error: {logo_path} not found!")
        return

    # If res_dir does not exist yet (e.g. before cap add android), we create it
    os.makedirs(res_dir, exist_ok=True)

    im = Image.open(logo_path).convert('RGBA')
    width, height = im.size

    # Densities and standard sizes for Android launcher icons
    # density: (legacy_icon_size, adaptive_foreground_size)
    densities = {
        'mipmap-mdpi': (48, 108),
        'mipmap-hdpi': (72, 162),
        'mipmap-xhdpi': (96, 216),
        'mipmap-xxhdpi': (144, 324),
        'mipmap-xxxhdpi': (192, 432)
    }

    for folder, (icon_size, fg_size) in densities.items():
        folder_path = os.path.join(res_dir, folder)
        os.makedirs(folder_path, exist_ok=True)

        # 1. Standard square launcher icon (high-definition Lanczos downsampling)
        square_icon = im.resize((icon_size, icon_size), Image.Resampling.LANCZOS)
        square_icon.save(os.path.join(folder_path, 'ic_launcher.png'), 'PNG', quality=95)

        # 2. Round launcher icon (smooth antialiased circular mask)
        # We render mask at 4x resolution then downsample for ultra smooth antialiased edges
        supersample = 4
        ss_size = icon_size * supersample
        mask_ss = Image.new('L', (ss_size, ss_size), 0)
        draw_ss = ImageDraw.Draw(mask_ss)
        draw_ss.ellipse((0, 0, ss_size, ss_size), fill=255)
        mask = mask_ss.resize((icon_size, icon_size), Image.Resampling.LANCZOS)

        round_icon = Image.new('RGBA', (icon_size, icon_size), (0, 0, 0, 0))
        round_icon.paste(square_icon, (0, 0), mask=mask)
        round_icon.save(os.path.join(folder_path, 'ic_launcher_round.png'), 'PNG', quality=95)

        # 3. Adaptive Foreground Icon
        # In Android adaptive icon (108dp canvas), the safe zone is the central 72dp (~66.6%)
        # We scale the logo to occupy 72% of fg_size and center it on a transparent canvas
        fg_canvas = Image.new('RGBA', (fg_size, fg_size), (0, 0, 0, 0))
        target_logo_size = int(fg_size * 0.72)
        scaled_logo = im.resize((target_logo_size, target_logo_size), Image.Resampling.LANCZOS)
        
        offset = (fg_size - target_logo_size) // 2
        fg_canvas.paste(scaled_logo, (offset, offset))
        fg_canvas.save(os.path.join(folder_path, 'ic_launcher_foreground.png'), 'PNG', quality=95)
        print(f"Generated crisp icons for {folder}: square={icon_size}px, round={icon_size}px, fg={fg_size}px")

    # 4. Create mipmap-anydpi-v26 adaptive icon XML definitions
    anydpi_dir = os.path.join(res_dir, 'mipmap-anydpi-v26')
    os.makedirs(anydpi_dir, exist_ok=True)

    adaptive_xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
</adaptive-icon>
"""
    with open(os.path.join(anydpi_dir, 'ic_launcher.xml'), 'w', encoding='utf-8') as f:
        f.write(adaptive_xml)

    with open(os.path.join(anydpi_dir, 'ic_launcher_round.xml'), 'w', encoding='utf-8') as f:
        f.write(adaptive_xml)

    # 5. Create background color resource (#ffffff matching the clean white logo background)
    values_dir = os.path.join(res_dir, 'values')
    os.makedirs(values_dir, exist_ok=True)
    
    bg_xml = """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">#ffffff</color>
</resources>
"""
    with open(os.path.join(values_dir, 'ic_launcher_background.xml'), 'w', encoding='utf-8') as f:
        f.write(bg_xml)

    print("Successfully generated all adaptive and legacy high-DPI Android icons!")

if __name__ == '__main__':
    generate_icons()
