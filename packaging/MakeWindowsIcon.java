import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Joins PNG pictures made by MakeIcon into a Windows .ico file (each picture stored as a PNG,
 * which Windows Vista and later read). Run: java packaging/MakeWindowsIcon.java iconset output.ico
 */
public class MakeWindowsIcon {
  private static final String[] PICTURES = {
    "icon_16x16.png", "icon_32x32.png", "icon_32x32@2x.png", "icon_128x128.png", "icon_256x256.png"
  };
  private static final int[] SIZES = {16, 32, 64, 128, 256};

  public static void main(String[] arguments) throws IOException {
    Path iconset = Path.of(arguments[0]);
    List<byte[]> pictures = new ArrayList<>();
    for (String picture : PICTURES) {
      pictures.add(Files.readAllBytes(iconset.resolve(picture)));
    }
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    DataOutputStream output = new DataOutputStream(bytes);
    writeShort(output, 0);
    writeShort(output, 1);
    writeShort(output, pictures.size());
    int offset = 6 + 16 * pictures.size();
    for (int index = 0; index < pictures.size(); index++) {
      int size = SIZES[index];
      output.writeByte(size >= 256 ? 0 : size);
      output.writeByte(size >= 256 ? 0 : size);
      output.writeByte(0);
      output.writeByte(0);
      writeShort(output, 1);
      writeShort(output, 32);
      writeInteger(output, pictures.get(index).length);
      writeInteger(output, offset);
      offset += pictures.get(index).length;
    }
    for (byte[] picture : pictures) {
      output.write(picture);
    }
    Files.write(Path.of(arguments[1]), bytes.toByteArray());
  }

  private static void writeShort(DataOutputStream output, int value) throws IOException {
    output.writeByte(value & 0xFF);
    output.writeByte((value >> 8) & 0xFF);
  }

  private static void writeInteger(DataOutputStream output, int value) throws IOException {
    writeShort(output, value & 0xFFFF);
    writeShort(output, (value >> 16) & 0xFFFF);
  }
}
