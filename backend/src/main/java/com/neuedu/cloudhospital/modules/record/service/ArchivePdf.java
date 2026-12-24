package com.neuedu.cloudhospital.modules.record.service;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.RecordResult;
import com.neuedu.cloudhospital.shared.enums.RecordStatus;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.DeflaterOutputStream;

/** A4 教学副本。用本机中文字体按页排版，无需发送病历给外部转换服务。 */
public final class ArchivePdf {
    private static final int WIDTH=1190, HEIGHT=1684, LEFT=92, END=1540;
    private final List<byte[]> pages=new ArrayList<>();
    private final String header;
    private final Font base=new Font(Font.SANS_SERIF,Font.PLAIN,24);
    private BufferedImage image;
    private Graphics2D g;
    private int y;

    private ArchivePdf(String header) {
        this.header=header;
        if (!base.canDisplay('病')) throw new RecordFailure(500,50003,"服务器缺少中文字体");
        newPage();
    }

    public static byte[] export(RecordResult result) throws IOException {
        var s=result.summary();
        RecordFailure.check(s.status()==RecordStatus.ARCHIVED,"只允许导出已归档病历");
        var pdf=new ArchivePdf("病历 "+s.recordId()+"    /    就诊 "+s.encounterId()+"    /    版本 "+s.version());
        var c=result.clinicalInfo();
        pdf.line("患者编号 "+s.patientId()+"     医生编号 "+s.doctorId()+"     归档时间 "+
                s.archivedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm XXX")));
        pdf.block("主诉",c.chiefComplaint());
        pdf.block("现病史",c.presentIllness());
        pdf.block("现病治疗情况",c.treatmentHistory());
        pdf.block("体格检查",c.physicalExamination());
        if (c.vitalSigns()!=null) for (var v:c.vitalSigns()) pdf.line(v.name()+"   "+v.value()+" "+v.unit());
        pdf.heading("已确认诊断");
        if (result.diagnoses().isEmpty()) pdf.line("未记录");
        for (var d:result.diagnoses()) pdf.line(d.diagnosisCode()+"   "+d.diagnosisName());
        pdf.heading("已确认处方");
        if (result.prescriptions().isEmpty()) pdf.line("无已确认处方");
        for (var p:result.prescriptions()) {
            pdf.line("处方编号 "+p.prescriptionId());
            for (var i:p.items()) pdf.line(String.join("   ",i.drugName(),i.dosage(),i.frequency(),
                    i.route(),i.duration(),i.quantity().toPlainString()+i.unit()));
        }
        pdf.block("诊疗意见",result.assessment());
        pdf.finishPage();
        return pdf.bytes();
    }

    private void newPage() {
        image=new BufferedImage(WIDTH,HEIGHT,BufferedImage.TYPE_BYTE_GRAY);
        g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0,0,WIDTH,HEIGHT);
        g.setColor(Color.DARK_GRAY);
        g.setFont(base.deriveFont(Font.BOLD,36f));
        g.drawString("云脑诊疗   门诊病历",LEFT,106);
        g.setFont(base.deriveFont(21f));
        g.drawString(header,LEFT,155);
        g.drawLine(LEFT,184,WIDTH-LEFT,184);
        g.drawLine(LEFT,1570,WIDTH-LEFT,1570);
        g.drawString("教学演示副本     仅供实训使用",LEFT,1614);
        g.drawString("第 "+(pages.size()+1)+" 页",WIDTH-210,1614);
        g.setColor(Color.BLACK);
        g.setFont(base);
        y=234;
    }

    /** 将本页的灰度像素压缩后保存，下一页可以重新使用绘图流程。 */
    private void finishPage() throws IOException {
        g.dispose();
        var out=new ByteArrayOutputStream();
        try (var compressed=new DeflaterOutputStream(out)) {
            compressed.write(((java.awt.image.DataBufferByte)image.getRaster().getDataBuffer()).getData());
        }
        pages.add(out.toByteArray());
    }

    /** 正文超出页脚上方的可用空间时先换页。标题还会预留首行正文的高度。 */
    private void room(int height) throws IOException {
        if (y+height>END) {
            finishPage();
            newPage();
        }
    }

    private void block(String label,String value) throws IOException {
        heading(label);
        line(value==null || value.isBlank() ? "未记录" : value);
    }

    private void heading(String name) throws IOException {
        room(88);
        g.setFont(base.deriveFont(Font.BOLD,26f));
        g.drawString(name,LEFT,y+14);
        g.setFont(base);
        y+=56;
    }

    /** 中英文宽度不同，按字体实际宽度折行。按 Unicode 码点前进，避免拆开一个字符。 */
    private void line(String value) throws IOException {
        for (String row:value.replace("\t","    ").split("\\R",-1)) {
            int start=0;
            do {
                room(0);
                int cursor=start,width=0;
                while (cursor<row.length()) {
                    int cp=row.codePointAt(cursor);
                    width+=g.getFontMetrics().charWidth(cp);
                    if (width>WIDTH-2*LEFT && cursor>start) break;
                    cursor+=Character.charCount(cp);
                }
                g.drawString(row.substring(start,cursor),LEFT,y);
                start=cursor;
                y+=37;
            } while(start<row.length());
        }
    }

    // PDF 1.4: catalog, page tree, then a page/content/grayscale image triple per sheet.
    private static void ascii(ByteArrayOutputStream out,String value) {
        out.writeBytes(value.getBytes(StandardCharsets.US_ASCII));
    }

    /** 写入页面、图像和索引。索引记录每个对象的字节位置，阅读器据此定位指定页面。 */
    private byte[] bytes() {
        var out=new ByteArrayOutputStream();
        var offsets=new ArrayList<Integer>();
        ascii(out,"%PDF-1.4\n");
        offsets.add(out.size());
        ascii(out,"1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n");
        offsets.add(out.size());
        ascii(out,"2 0 obj << /Type /Pages /Count "+pages.size()+" /Kids [");
        for(int i=0;i<pages.size();i++) ascii(out,(3+i*3)+" 0 R ");
        ascii(out,"] >> endobj\n");
        for (byte[] data:pages) {
            int n=offsets.size()+1;
            offsets.add(out.size());
            ascii(out,n+" 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "+
                    "/Resources << /XObject << /Sheet "+(n+2)+" 0 R >> >> /Contents "+(n+1)+" 0 R >> endobj\n");
            String draw="q 595 0 0 842 0 0 cm /Sheet Do Q\n";
            offsets.add(out.size());
            ascii(out,(n+1)+" 0 obj << /Length "+draw.length()+" >>\nstream\n"+draw+"endstream\nendobj\n");
            offsets.add(out.size());
            ascii(out,(n+2)+" 0 obj << /Type /XObject /Subtype /Image /Width "+WIDTH+" /Height "+HEIGHT+
                    " /ColorSpace /DeviceGray /BitsPerComponent 8 /Filter /FlateDecode /Length "+data.length+" >>\nstream\n");
            out.writeBytes(data);
            ascii(out,"\nendstream\nendobj\n");
        }
        int xref=out.size(), size=offsets.size()+1;
        ascii(out,"xref\n0 "+size+"\n0000000000 65535 f \n");
        for(int offset:offsets) ascii(out,String.format(Locale.ROOT,"%010d 00000 n \n",offset));
        ascii(out,"trailer << /Size "+size+" /Root 1 0 R >>\nstartxref\n"+xref+"\n%%EOF\n");
        return out.toByteArray();
    }
}
