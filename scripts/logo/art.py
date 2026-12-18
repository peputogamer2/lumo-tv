"""Arte del lonco (viewBox 108x108), una sola fuente para SVG y vector de Android.

Cada capa: dict(fill=..., d=..., alpha=1.0) o dict(stroke=..., w=..., d=..., alpha=1.0).
"""

HAIR = "#1B1718"
HAIR_HI = "#2E2729"
SKIN = "#B9825C"
SKIN_LIGHT = "#CB9670"
SKIN_SHADE = "#9A6747"
SKIN_DEEP = "#7E5238"
LIP = "#7A4634"
EYE = "#1A1210"
WHITE = "#EDE3D6"
BAND = "#9E2230"
BAND_DARK = "#5E1119"
SILVER = "#D8DCE3"
SILVER_SHADE = "#8F96A3"
PONCHO = "#221C1E"
PONCHO_HI = "#33292C"
STRIPE_A = "#26E6C3"  # acento de la marca
STRIPE_B = "#9E2230"

LONCO = [
    # Pelo largo por detrás (cae hasta los hombros)
    dict(fill=HAIR, d="M54,23C68,23 78,33 78,48C78,62 80,74 82,88L26,88C28,74 30,62 30,48C30,33 40,23 54,23Z"),
    # Poncho (makuñ)
    dict(fill=PONCHO, d="M14,108C16,94 26,86 40,83L54,90L68,83C82,86 92,94 94,108Z"),
    dict(fill=PONCHO_HI, d="M40,83L54,90L68,83C72,84 75,85 78,86L54,97L30,86C33,85 36,84 40,83Z"),
    # Franjas del poncho
    dict(fill=STRIPE_B, d="M21,92C30,89 42,89.5 54,95C66,89.5 78,89 87,92L89,95.5C79,92.6 67,93 54,99C41,93 29,92.6 19,95.5Z"),
    dict(fill=STRIPE_A, d="M18,97.5C29,95 41,95.5 54,101.2C67,95.5 79,95 90,97.5L91,100.5C80,98.2 68,98.6 54,104.4C40,98.6 28,98.2 17,100.5Z"),
    # Cuello
    dict(fill=SKIN_SHADE, d="M45,72L63,72L64,86C60,89 57,90 54,90C51,90 48,89 44,86Z"),
    dict(fill=SKIN_DEEP, d="M45,74C49,79 59,79 63,74L63.4,79C59,82 49,82 44.6,79Z", alpha=0.6),
    # Rostro (mandíbula ancha, pómulos marcados)
    dict(fill=SKIN, d="M54,30C64.5,30 71,38 71,50C71,55 70.6,59 69.4,63C68,68 65,73 61,76.5C58.6,78.4 56.4,79 54,79C51.6,79 49.4,78.4 47,76.5C43,73 40,68 38.6,63C37.4,59 37,55 37,50C37,38 43.5,30 54,30Z"),
    # Orejas
    dict(fill=SKIN_SHADE, d="M37.4,53C35,51.5 33.2,53 33.6,56.5C34,60 35.6,63 38.4,63.6Z"),
    dict(fill=SKIN_SHADE, d="M70.6,53C73,51.5 74.8,53 74.4,56.5C74,60 72.4,63 69.6,63.6Z"),
    # Sombra lateral del rostro (luz desde la izquierda)
    dict(fill=SKIN_SHADE, d="M63,33C68.5,36 71,42 71,50C71,55 70.6,59 69.4,63C68,68 65,73 61,76.5C58.6,78.4 56.4,79 54,79C58,76 62,70 63.6,63C65,57 65.6,46 63,33Z", alpha=0.5),
    # Luz en pómulo izquierdo y frente
    dict(fill=SKIN_LIGHT, d="M41.5,58C42.5,55.5 45.5,54.6 48.4,55.6C47,58.6 44.4,60.4 41.8,60.6Z", alpha=0.9),
    dict(fill=SKIN_LIGHT, d="M44,38C47,35 52,34 56,35C51,36.4 47,39 45,42Z", alpha=0.7),
    # Pelo: raya al medio y mechones sobre la frente
    dict(fill=HAIR, d="M54,27.5C64,27.5 71.5,34 72.5,44L71,46C69,39 64,35.4 58,34.6L54,37L50,34.6C44,35.4 39,39 37,46L35.5,44C36.5,34 44,27.5 54,27.5Z"),
    dict(fill=HAIR_HI, d="M53.4,28.4C48,29 42,32.4 39.2,38.6C42.4,34.8 47,32.4 52.6,31.6Z", alpha=0.9),
    # Mechones a los lados del rostro
    dict(fill=HAIR, d="M37.2,46C35.4,52 35.6,62 37.6,72C38.6,77 40.4,82 42.4,86L36,87C33.6,80 32.4,70 32.8,60C33,53 34.2,48 37.2,46Z"),
    dict(fill=HAIR, d="M70.8,46C72.6,52 72.4,62 70.4,72C69.4,77 67.6,82 65.6,86L72,87C74.4,80 75.6,70 75.2,60C75,53 73.8,48 70.8,46Z"),
    # Trarilonko (cintillo tejido rojo) + chapa de plata
    dict(fill=BAND, d="M35,42.2C41,38.6 47.4,37 54,37C60.6,37 67,38.6 73,42.2L72.6,47.6C66.6,44.4 60.4,43 54,43C47.6,43 41.4,44.4 35.4,47.6Z"),
    dict(fill=BAND_DARK, d="M35.3,46C41.3,42.9 47.6,41.4 54,41.4C60.4,41.4 66.7,42.9 72.7,46L72.6,47.6C66.6,44.4 60.4,43 54,43C47.6,43 41.4,44.4 35.4,47.6Z"),
    dict(stroke=WHITE, w=0.75, d="M38,43.4L40.2,41.4L42.4,43L44.6,40.8L46.8,42.4L49,40.4M59,40.4L61.2,42.4L63.4,40.8L65.6,43L67.8,41.4L70,43.4", alpha=0.85),
    dict(fill=SILVER_SHADE, d="M54,36.6m-4.2,3.4a4.2,4.2 0 1,0 8.4,0a4.2,4.2 0 1,0 -8.4,0"),
    dict(fill=SILVER, d="M54,36.6m-3.4,3.2a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0"),
    dict(fill=SILVER_SHADE, d="M54,37.4L55.2,39.8L54,42.2L52.8,39.8Z"),
    # Cejas (rectas y gruesas)
    dict(fill=HAIR, d="M42,51.2C44.6,49.6 47.8,49.4 50.6,50.2L50.4,51.8C47.8,51.2 45,51.4 42.4,52.6Z"),
    dict(fill=HAIR, d="M66,51.2C63.4,49.6 60.2,49.4 57.4,50.2L57.6,51.8C60.2,51.2 63,51.4 65.6,52.6Z"),
    # Ojos (almendrados, párpado marcado)
    dict(fill=WHITE, d="M43.4,55.6C45,54 48.4,54 50,55.6C48.4,56.8 45,56.8 43.4,55.6Z"),
    dict(fill=WHITE, d="M64.6,55.6C63,54 59.6,54 58,55.6C59.6,56.8 63,56.8 64.6,55.6Z"),
    dict(fill=EYE, d="M46.7,55.5m-1.25,0a1.25,1.25 0 1,0 2.5,0a1.25,1.25 0 1,0 -2.5,0"),
    dict(fill=EYE, d="M61.3,55.5m-1.25,0a1.25,1.25 0 1,0 2.5,0a1.25,1.25 0 1,0 -2.5,0"),
    dict(stroke=SKIN_DEEP, w=0.9, d="M43,55.4C44.8,53.4 48.6,53.4 50.4,55.4M65,55.4C63.2,53.4 59.4,53.4 57.6,55.4"),
    dict(stroke=SKIN_DEEP, w=0.6, d="M44.4,57.6C46,58.4 48,58.4 49.4,57.8M63.6,57.6C62,58.4 60,58.4 58.6,57.8", alpha=0.7),
    # Nariz (ancha, con sombra)
    dict(fill=SKIN_SHADE, d="M55.6,55.6C56.2,59 57.4,62 58.6,64.2C58,65.6 56.4,66.2 54.8,66C56.4,65 56.8,63.6 56.4,62Z", alpha=0.9),
    dict(fill=SKIN_DEEP, d="M50,64.6C50.8,63.4 52,63.4 52.8,64.6C52.2,65.6 51,65.8 50,64.6ZM58,64.6C57.2,63.4 56,63.4 55.2,64.6C55.8,65.6 57,65.8 58,64.6Z"),
    dict(stroke=SKIN_DEEP, w=0.8, d="M49.2,64C49,65.6 50.4,66.6 52,66.4M58.8,64C59,65.6 57.6,66.6 56,66.4", alpha=0.8),
    # Pliegues nasolabiales
    dict(stroke=SKIN_DEEP, w=0.6, d="M48.4,65.2C47.4,67.4 47.4,69.4 48.2,71M59.6,65.2C60.6,67.4 60.6,69.4 59.8,71", alpha=0.55),
    # Boca (expresión serena)
    dict(fill=LIP, d="M49.6,70.2C51.6,69.4 52.8,69.8 54,70.2C55.2,69.8 56.4,69.4 58.4,70.2C56.6,70.8 51.4,70.8 49.6,70.2Z"),
    dict(fill=LIP, d="M50.4,70.6C52.4,72.4 55.6,72.4 57.6,70.6C55.6,71.2 52.4,71.2 50.4,70.6Z", alpha=0.75),
    # Mentón
    dict(fill=SKIN_SHADE, d="M51,75.4C52.6,76.2 55.4,76.2 57,75.4C56,76.8 52,76.8 51,75.4Z", alpha=0.7),
]
