import pathlib,zipfile
p=pathlib.Path(__file__).parent/"src/main/assets"
fb2='''<?xml version="1.0" encoding="utf-8"?>
<FictionBook xmlns="http://www.gribuser.ru/xml/fictionbook/2.0">
<description><title-info><genre>prose</genre><author><first-name>Test</first-name><last-name>Fixture</last-name></author><book-title>Neutral FB2</book-title><lang>en</lang></title-info></description>
<body>
<section><title><p>First chapter</p></title>
<p>NEUTRAL FB2 content, generated for this test.</p>
</section></body></FictionBook>
'''
(p/"neutral.fb2").write_text(fb2)
with zipfile.ZipFile(p/"neutral.fb2.zip","w") as z:z.writestr("book.fb2",fb2)
(p/"neutral.txt").write_text("NEUTRAL TEXT generated for reader test.")
(p/"neutral.html").write_text("<html><body><h1>NEUTRAL HTML</h1><p>Original test content.</p></body></html>")
with zipfile.ZipFile(p/"neutral.xps","w") as z:
 z.writestr("[Content_Types].xml",'''<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="fdseq" ContentType="application/vnd.ms-package.xps-fixeddocumentsequence+xml"/><Default Extension="fdoc" ContentType="application/vnd.ms-package.xps-fixeddocument+xml"/><Default Extension="fpage" ContentType="application/vnd.ms-package.xps-fixedpage+xml"/></Types>''')
 z.writestr("_rels/.rels",'''<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="R1" Type="http://schemas.microsoft.com/xps/2005/06/fixedrepresentation" Target="/FixedDocSeq.fdseq"/></Relationships>''')
 z.writestr("FixedDocSeq.fdseq",'''<FixedDocumentSequence xmlns="http://schemas.microsoft.com/xps/2005/06"><DocumentReference Source="/Documents/1/FixedDoc.fdoc"/></FixedDocumentSequence>''')
 z.writestr("Documents/1/FixedDoc.fdoc",'''<FixedDocument xmlns="http://schemas.microsoft.com/xps/2005/06"><PageContent Source="Pages/1.fpage"/></FixedDocument>''')
 z.writestr("Documents/1/Pages/1.fpage",'''<FixedPage Width="800" Height="600" xmlns="http://schemas.microsoft.com/xps/2005/06" xml:lang="en-US"><Path Fill="#FFFF0000" Data="M 100,100 L 400,100 400,300 100,300 Z"/></FixedPage>''')
