package com.genymobile.scrcpy.control;

import com.genymobile.scrcpy.model.Position;

/**
 * Union of all supported event types, identified by their {@code type}.
 */
public final class ControlMessage {

    public static final int TYPE_INJECT_KEYCODE = 0;
    public static final int TYPE_INJECT_TEXT = 1;
    public static final int TYPE_INJECT_TOUCH_EVENT = 2;
    public static final int TYPE_INJECT_SCROLL_EVENT = 3;
    public static final int TYPE_BACK_OR_SCREEN_ON = 4;
    public static final int TYPE_EXPAND_NOTIFICATION_PANEL = 5;
    public static final int TYPE_EXPAND_SETTINGS_PANEL = 6;
    public static final int TYPE_COLLAPSE_PANELS = 7;
    public static final int TYPE_GET_CLIPBOARD = 8;
    public static final int TYPE_SET_CLIPBOARD = 9;
    public static final int TYPE_SET_DISPLAY_POWER = 10;
    public static final int TYPE_ROTATE_DEVICE = 11;
    public static final int TYPE_UHID_CREATE = 12;
    public static final int TYPE_UHID_INPUT = 13;
    public static final int TYPE_UHID_DESTROY = 14;
    public static final int TYPE_OPEN_HARD_KEYBOARD_SETTINGS = 15;
    public static final int TYPE_START_APP = 16;
    public static final int TYPE_RESET_VIDEO = 17;
    public static final int TYPE_CAMERA_SET_TORCH = 18;
    public static final int TYPE_CAMERA_ZOOM_IN = 19;
    public static final int TYPE_CAMERA_ZOOM_OUT = 20;
    public static final int TYPE_RESIZE_DISPLAY = 21;
    public static final int TYPE_SCAN_FILE = 22;
    // Not in upstream scrcpy: two fingers touch the display. u8 action (one of TOUCHPAD_), i32 x and i32 y of the first finger, the position
    // of the second, u64 time (of the client's clock, in ms).
    public static final int TYPE_TOUCH_PAIR = 120;
    // Not in upstream scrcpy: two fingers scroll on the client's touchpad. u8 action (one of TOUCHPAD_), position (where the pointer is),
    // f32 dx, f32 dy (how far the content moves since the last message, in video pixels), u64 time (of the client's clock, in ms).
    // With TOUCHPAD_BEGIN, dx is the distance that apps ignore before they scroll (Android's touch slop). It is added to the first step.
    public static final int TYPE_TOUCHPAD_SCROLL = 121;
    // Not in upstream scrcpy: who plays the sound, for audio_switch=true. u8 1 for the device, 0 for the client. Then u16 n and n times
    // u32, the uids of apps that the device must not play even so.
    public static final int TYPE_SET_AUDIO_ON_DEVICE = 122;
    // Not in upstream scrcpy: like TYPE_RESIZE_DISPLAY, plus the density. u16 width, u16 height, u16 dpi.
    public static final int TYPE_RESIZE_DISPLAY_DPI = 123;
    // Not in upstream scrcpy: change the bit rate of the running video encoder. u32, bits per second.
    public static final int TYPE_SET_VIDEO_BIT_RATE = 124;
    // Not in upstream scrcpy: send a key frame soon, without a new encoder if possible. No payload.
    public static final int TYPE_REQUEST_KEY_FRAME = 125;
    // Not in upstream scrcpy: say what not to send, while the display lives on. 1 byte, the sum of the PAUSE_ values, 0 for nothing.
    public static final int TYPE_SET_CAPTURE_PAUSED = 126;
    // Not in upstream scrcpy: the client is still there. No payload.
    public static final int TYPE_HEARTBEAT = 127;

    public static final int TOUCHPAD_BEGIN = 0;
    public static final int TOUCHPAD_END = 1;
    public static final int TOUCHPAD_MOVE = 2;
    // The scroll does not count, or the fingers rest on the touchpad: what still moves has to stop.
    public static final int TOUCHPAD_STOP = 3;

    public static final int PAUSE_VIDEO = 1;
    public static final int PAUSE_AUDIO = 1 << 1;

    public static final long SEQUENCE_INVALID = 0;

    public static final int COPY_KEY_NONE = 0;
    public static final int COPY_KEY_COPY = 1;
    public static final int COPY_KEY_CUT = 2;

    private int type;
    private String text;
    private int metaState; // KeyEvent.META_*
    private int action; // KeyEvent.ACTION_* or MotionEvent.ACTION_*
    private int keycode; // KeyEvent.KEYCODE_*
    private int actionButton; // MotionEvent.BUTTON_*
    private int buttons; // MotionEvent.BUTTON_*
    private long pointerId;
    private float pressure;
    private Position position;
    private Position firstPosition;
    private float hScroll;
    private float vScroll;
    private long time;
    private int copyKey;
    private boolean paste;
    private int repeat;
    private long sequence;
    private int id;
    private byte[] data;
    private boolean on;
    private int vendorId;
    private int productId;
    private int width;
    private int height;
    private int dpi;
    private int bitRate;
    private int paused; // PAUSE_*
    private int[] uids;

    private ControlMessage() {
    }

    public static ControlMessage createInjectKeycode(int action, int keycode, int repeat, int metaState) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_INJECT_KEYCODE;
        msg.action = action;
        msg.keycode = keycode;
        msg.repeat = repeat;
        msg.metaState = metaState;
        return msg;
    }

    public static ControlMessage createInjectText(String text) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_INJECT_TEXT;
        msg.text = text;
        return msg;
    }

    public static ControlMessage createInjectTouchEvent(int action, long pointerId, Position position, float pressure, int actionButton,
            int buttons) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_INJECT_TOUCH_EVENT;
        msg.action = action;
        msg.pointerId = pointerId;
        msg.pressure = pressure;
        msg.position = position;
        msg.actionButton = actionButton;
        msg.buttons = buttons;
        return msg;
    }

    public static ControlMessage createInjectScrollEvent(Position position, float hScroll, float vScroll, int buttons) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_INJECT_SCROLL_EVENT;
        msg.position = position;
        msg.hScroll = hScroll;
        msg.vScroll = vScroll;
        msg.buttons = buttons;
        return msg;
    }

    public static ControlMessage createBackOrScreenOn(int action) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_BACK_OR_SCREEN_ON;
        msg.action = action;
        return msg;
    }

    public static ControlMessage createGetClipboard(int copyKey) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_GET_CLIPBOARD;
        msg.copyKey = copyKey;
        return msg;
    }

    public static ControlMessage createSetClipboard(long sequence, String text, boolean paste) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_SET_CLIPBOARD;
        msg.sequence = sequence;
        msg.text = text;
        msg.paste = paste;
        return msg;
    }

    public static ControlMessage createSetDisplayPower(boolean on) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_SET_DISPLAY_POWER;
        msg.on = on;
        return msg;
    }

    public static ControlMessage createEmpty(int type) {
        ControlMessage msg = new ControlMessage();
        msg.type = type;
        return msg;
    }

    public static ControlMessage createUhidCreate(int id, int vendorId, int productId, String name, byte[] reportDesc) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_UHID_CREATE;
        msg.id = id;
        msg.vendorId = vendorId;
        msg.productId = productId;
        msg.text = name;
        msg.data = reportDesc;
        return msg;
    }

    public static ControlMessage createUhidInput(int id, byte[] data) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_UHID_INPUT;
        msg.id = id;
        msg.data = data;
        return msg;
    }

    public static ControlMessage createUhidDestroy(int id) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_UHID_DESTROY;
        msg.id = id;
        return msg;
    }

    public static ControlMessage createStartApp(String name) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_START_APP;
        msg.text = name;
        return msg;
    }

    public static ControlMessage createCameraSetTorch(boolean on) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_CAMERA_SET_TORCH;
        msg.on = on;
        return msg;
    }

    public static ControlMessage createResizeDisplay(int width, int height) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_RESIZE_DISPLAY;
        msg.width = width;
        msg.height = height;
        return msg;
    }

    public static ControlMessage createTouchPair(int action, Position first, Position second, long time) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_TOUCH_PAIR;
        msg.action = action;
        msg.firstPosition = first;
        msg.position = second;
        msg.time = time;
        return msg;
    }

    public static ControlMessage createTouchpadScroll(int action, Position position, float dx, float dy, long time) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_TOUCHPAD_SCROLL;
        msg.action = action;
        msg.position = position;
        msg.hScroll = dx;
        msg.vScroll = dy;
        msg.time = time;
        return msg;
    }

    public static ControlMessage createResizeDisplayDpi(int width, int height, int dpi) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_RESIZE_DISPLAY_DPI;
        msg.width = width;
        msg.height = height;
        msg.dpi = dpi;
        return msg;
    }

    public static ControlMessage createSetVideoBitRate(int bitRate) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_SET_VIDEO_BIT_RATE;
        msg.bitRate = bitRate;
        return msg;
    }

    public static ControlMessage createSetCapturePaused(int paused) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_SET_CAPTURE_PAUSED;
        msg.paused = paused;
        return msg;
    }

    public static ControlMessage createSetAudioOnDevice(boolean on, int[] uids) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_SET_AUDIO_ON_DEVICE;
        msg.on = on;
        msg.uids = uids;
        return msg;
    }

    public static ControlMessage createScanFile(String path) {
        ControlMessage msg = new ControlMessage();
        msg.type = TYPE_SCAN_FILE;
        msg.text = path;
        return msg;
    }

    public int getType() {
        return type;
    }

    public String getText() {
        return text;
    }

    public int getMetaState() {
        return metaState;
    }

    public int getAction() {
        return action;
    }

    public int getKeycode() {
        return keycode;
    }

    public int getActionButton() {
        return actionButton;
    }

    public int getButtons() {
        return buttons;
    }

    public long getPointerId() {
        return pointerId;
    }

    public float getPressure() {
        return pressure;
    }

    public Position getPosition() {
        return position;
    }

    public float getHScroll() {
        return hScroll;
    }

    public float getVScroll() {
        return vScroll;
    }

    public int getCopyKey() {
        return copyKey;
    }

    public boolean getPaste() {
        return paste;
    }

    public int getRepeat() {
        return repeat;
    }

    public long getSequence() {
        return sequence;
    }

    public int getId() {
        return id;
    }

    public byte[] getData() {
        return data;
    }

    public boolean getOn() {
        return on;
    }

    public int getVendorId() {
        return vendorId;
    }

    public int getProductId() {
        return productId;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public Position getFirstPosition() {
        return firstPosition;
    }

    public long getTime() {
        return time;
    }

    public int getDpi() {
        return dpi;
    }

    public int getBitRate() {
        return bitRate;
    }

    public int getPaused() {
        return paused;
    }

    public int[] getUids() {
        return uids;
    }
}
