package app.lawnchair.personal;

import android.graphics.Path;

/** Outline marks in the same 24-unit viewport as QuickBar. Created only when binding. */
final class QuickMark {
    private static final Path.Direction CW = Path.Direction.CW;

    private static void stroke(Path p, float... xy) {
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
    }

    static Path path(String mark) {
        Path p = new Path();
        switch (mark) {
            case "STAR":
                stroke(p,12,2,15.2f,8.4f,22,9.3f,17,14.4f,18.2f,21.3f,
                        12,18,5.8f,21.3f,7,14.4f,2,9.3f,8.8f,8.4f);
                p.close(); break;
            case "HEART":
                p.moveTo(12,21); p.cubicTo(8,18,2,13,2,9);
                p.cubicTo(2,3,8,1,12,6); p.cubicTo(16,1,22,3,22,9);
                p.cubicTo(22,13,16,18,12,21); break;
            case "BOLT":
                stroke(p,14,2,4,14,11,14,10,22,20,10,13,10); p.close(); break;
            case "MOON":
                p.moveTo(10,2); p.cubicTo(0,4,-1,20,11,22); p.quadTo(19,23,22,14);
                p.cubicTo(15,17,7,10,10,2); break;
            case "SUN": case "DISPLAY":
                p.addCircle(12,12,4.5f,CW);
                for (int i = 0; i < 8; i++) {
                    float x = (float) Math.cos(i * Math.PI / 4), y = (float) Math.sin(i * Math.PI / 4);
                    stroke(p,12+8*x,12+8*y,12+10*x,12+10*y);
                }
                break;
            case "MUSIC":
                p.addOval(2,15,9,21,CW); p.addOval(14,12,21,18,CW);
                stroke(p,9,18,9,6,21,3,21,15); stroke(p,9,10,21,7); break;
            case "CAMERA":
                stroke(p,4,6,8,6,10,3,14,3,16,6,20,6); p.quadTo(22,6,22,8);
                p.lineTo(22,18); p.quadTo(22,20,20,20); p.lineTo(4,20);
                p.quadTo(2,20,2,18); p.lineTo(2,8); p.quadTo(2,6,4,6);
                p.addCircle(12,13,4,CW); break;
            case "PHOTOS":
                p.addRoundRect(2,3,22,21,4,4,CW); p.addCircle(8,9,2,CW);
                stroke(p,3,19,8,14,11,17,17,10,22,15); break;
            case "CHAT":
                p.moveTo(3,21); p.lineTo(4,16); p.cubicTo(-1,9,5,3,12,3);
                p.cubicTo(26,3,25,22,9,19); p.close();
                stroke(p,8,9,16,9); stroke(p,8,13,13,13); break;
            case "MAIL":
                p.addRoundRect(2,4,22,20,3,3,CW); stroke(p,3,6,12,13,21,6); break;
            case "PHONE":
                stroke(p,3,3,8,3,10,8,7,11); p.quadTo(9,15,13,17);
                p.lineTo(16,14); p.lineTo(21,16); p.lineTo(21,21);
                p.cubicTo(12,23,1,12,3,3); break;
            case "PIN": case "LOCATION":
                p.moveTo(12,22); p.cubicTo(10,20,4,14,4,10); p.arcTo(4,2,20,18,180,180,false);
                p.cubicTo(20,14,14,20,12,22); p.addCircle(12,10,2.7f,CW); break;
            case "HOME":
                stroke(p,2,11,12,2,22,11); stroke(p,5,9,5,21,10,21,10,15,14,15,14,21,19,21,19,9);
                break;
            case "CLOCK":
                p.addCircle(12,12,9.5f,CW); stroke(p,12,6,12,12,16,14); break;
            case "CALENDAR":
                p.addRoundRect(3,4,21,21,3,3,CW); stroke(p,3,10,21,10);
                stroke(p,8,2,8,6); stroke(p,16,2,16,6); stroke(p,8,15,11,15); break;
            case "SETTINGS":
                p.addCircle(12,12,7.6f,CW); p.addCircle(12,12,3,CW);
                for (int i = 0; i < 8; i++) {
                    float x = (float) Math.cos(i * Math.PI / 4), y = (float) Math.sin(i * Math.PI / 4);
                    stroke(p,12+8*x,12+8*y,12+10*x,12+10*y);
                }
                break;
            case "WIFI":
                for (int radius : new int[]{5,10,15})
                    p.addArc(12-radius,20-radius,12+radius,20+radius,228,84);
                p.addCircle(12,20,.6f,CW); break;
            case "BLUETOOTH":
                stroke(p,5,6,18,17,12,22,12,2,18,7,5,18); break;
            case "INTERNET":
                p.addCircle(12,12,10,CW); p.addOval(8,2,16,22,CW); stroke(p,2,12,22,12); break;
            case "SOUND":
                stroke(p,2,9,6,9,11,5,11,19,6,15,2,15); p.close();
                p.addArc(5,6,17,18,-40,80); p.addArc(1,2,21,22,-40,80); break;
            case "BATTERY":
                p.addRoundRect(2,6,19,18,3,3,CW); stroke(p,22,10,22,14);
                stroke(p,5,10,5,14); stroke(p,8,10,8,14); stroke(p,11,10,11,14); break;
            case "NOTICES":
                p.moveTo(4,17); p.lineTo(20,17); p.quadTo(18,15,18,10);
                p.arcTo(6,4,18,16,0,-180,false); p.quadTo(6,15,4,17);
                stroke(p,12,2,12,4); p.addArc(9,16,15,22,45,90); break;
            default: throw new IllegalArgumentException(mark);
        }
        return p;
    }
}
