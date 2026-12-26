from pathlib import Path
import base64, zipfile
out=Path(r'D:\AI\Work\fixtures'); out.mkdir(parents=True,exist_ok=True)
cover=Path(r'E:\DEVELOP\Book\app\src\main\assets\covers\seed_04.png').read_bytes()
cover64=base64.b64encode(cover).decode('ascii')
def fb2(title='Станция у туманной реки', cover64=cover64, body_extra='', with_cover=True, bad_title=False):
    cover_xml='<coverpage><image l:href="#cover.png"/></coverpage>' if with_cover else ''
    binary=f'<binary id="cover.png" content-type="image/png">{cover64}</binary>' if with_cover else ''
    title_tag='' if bad_title else f'<title>{title}</title>'
    return f'''<?xml version="1.0" encoding="UTF-8"?>
<FictionBook xmlns="http://www.gribuser.ru/xml/fb2.0" xmlns:l="http://www.w3.org/1999/xlink">
<description><title-info>
<genre>sf_fantasy</genre><genre>adventure</genre>
<author><first-name>Мария</first-name><middle-name>Ильинична</middle-name><last-name>Ветрова</last-name></author>
{title_tag}
{cover_xml}
<annotation><p>Молодая инженер Ася приезжает на забытую станцию у туманной реки, чтобы починить старый маяк связи. Но каждый вечер в эфире звучит голос, которого не должно быть.</p><p>Тихая история о памяти, выборе и людях, которые остаются на своём месте.</p></annotation>
<keywords>станция, туман, река, память, маяк</keywords><date>2020</date><lang>ru</lang><src-lang>de</src-lang>
<translator><first-name>Ольга</first-name><last-name>Северова</last-name></translator>
<sequence name="Хроники Туманной реки" number="2"/>
</title-info>
<publish-info><publisher>Северное издательство</publisher><year>2023</year><isbn>978-5-12345-678-9</isbn><city>Архангельск</city></publish-info>
<document-info><id>fixture-station-001</id><version>2.1</version><date value="2023-04-12">2023-04-12</date><program-used>ReaderDiary Fixture Generator</program-used></document-info>
</description>
<body><title><p>Станция у туманной реки</p></title><section><title><p>Глава первая. Поезд в никуда</p></title><p>{'Туман поднимался над рекой медленно, как занавес. ' * 35}</p><p>Вдалеке блестел огонь старого маяка.</p></section><section><title><p>Глава вторая. Голос в эфире</p></title><p>{'Ася слушала тишину и слышала в ней чужое дыхание. ' * 28}</p></section>{body_extra}</body>
{binary}
</FictionBook>'''.encode('utf-8')
(out/'Test_Book.fb2').write_bytes(fb2())
with zipfile.ZipFile(out/'Test_Book_Zipped.fb2.zip','w',zipfile.ZIP_DEFLATED) as z:
    z.writestr('sample/readme.txt','ReaderDiary fixture')
    z.writestr('sample/Test_Book.fb2',fb2(title='Станция у туманной реки (ZIP)'))
(out/'Broken_Book.fb2').write_text('<?xml version="1.0"?><FictionBook><description><title-info><title>Broken</title>',encoding='utf-8')
(out/'No_Title.fb2').write_bytes(fb2(bad_title=True))
# duplicate-title second file with different/no ISBN and no cover
(out/'Test_Book_Duplicate.fb2').write_bytes(fb2(with_cover=False))
for p in out.iterdir(): print(p.name,p.stat().st_size)
