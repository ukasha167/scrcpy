package com.genymobile.scrcpy.audio;

import com.genymobile.scrcpy.AndroidVersions;
import com.genymobile.scrcpy.FakeContext;
import com.genymobile.scrcpy.util.Ln;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaCodec;
import android.os.Build;
import android.util.Pair;

import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AudioPlaybackCapture implements AudioCapture {

    private static final int NOBODY = -1; // a uid that no app has

    private final boolean keepPlayingOnDevice;
    private final AudioSwitch audioSwitch; // may be null

    private Class<?> audioPolicyClass; // android.media.audiopolicy.AudioPolicy.class
    private Object audioPolicy; // instance of hidden class android.media.audiopolicy.AudioPolicy
    private Object audioMix; // instance of hidden class android.media.audiopolicy.AudioMix

    private AudioRecord recorder;
    private AudioRecordReader reader;

    public AudioPlaybackCapture(boolean keepPlayingOnDevice, AudioSwitch audioSwitch) {
        this.keepPlayingOnDevice = keepPlayingOnDevice;
        this.audioSwitch = audioSwitch;
    }

    /**
     * @param uids the apps to capture, or {@code null} for all apps. A rule must match something, so an empty array matches a uid that no
     * app has.
     */
    @SuppressLint("PrivateApi")
    private Object createMixingRule(int[] uids) throws ReflectiveOperationException {
        Class<?> audioMixingRuleClass = Class.forName("android.media.audiopolicy.AudioMixingRule");
        Class<?> audioMixingRuleBuilderClass = Class.forName("android.media.audiopolicy.AudioMixingRule$Builder");

        // AudioMixingRule.Builder audioMixingRuleBuilder = new AudioMixingRule.Builder();
        Object audioMixingRuleBuilder = audioMixingRuleBuilderClass.getConstructor().newInstance();

        // audioMixingRuleBuilder.setTargetMixRole(AudioMixingRule.MIX_ROLE_PLAYERS);
        int mixRolePlayersConstant = audioMixingRuleClass.getField("MIX_ROLE_PLAYERS").getInt(null);
        Method setTargetMixRoleMethod = audioMixingRuleBuilderClass.getMethod("setTargetMixRole", int.class);
        setTargetMixRoleMethod.invoke(audioMixingRuleBuilder, mixRolePlayersConstant);

        List<Integer> usages = new ArrayList<>();
        usages.add(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY);
        usages.add(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE);
        usages.add(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION);
        usages.add(AudioAttributes.USAGE_ASSISTANT);
        usages.add(AudioAttributes.USAGE_GAME);
        usages.add(AudioAttributes.USAGE_MEDIA);
        usages.add(AudioAttributes.USAGE_NOTIFICATION);
        usages.add(AudioAttributes.USAGE_NOTIFICATION_EVENT);
        usages.add(AudioAttributes.USAGE_UNKNOWN);
        if (audioSwitch == null) {
            usages.add(AudioAttributes.USAGE_ALARM);
            usages.add(AudioAttributes.USAGE_NOTIFICATION_RINGTONE);
            usages.add(AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING);
        }

        // With an audio switch, alarms, ringtones and calls always stay on the device
        if (audioSwitch == null && Build.VERSION.SDK_INT >= AndroidVersions.API_34_ANDROID_14) {
            // Capturing USAGE_VOICE_COMMUNICATION requires the CAPTURE_VOICE_COMMUNICATION_OUTPUT permission, which is granted to the shell only
            // since Android 14
            usages.add(AudioAttributes.USAGE_VOICE_COMMUNICATION);

            // audioMixingRuleBuilder.voiceCommunicationCaptureAllowed(true);
            Method voiceCommunicationCaptureAllowedMethod = audioMixingRuleBuilderClass.getMethod("voiceCommunicationCaptureAllowed",
                    boolean.class);
            voiceCommunicationCaptureAllowedMethod.invoke(audioMixingRuleBuilder, true);
        }

        int ruleMatchAttributeUsageConstant = audioMixingRuleClass.getField("RULE_MATCH_ATTRIBUTE_USAGE").getInt(null);
        Method addMixRuleMethod = audioMixingRuleBuilderClass.getMethod("addMixRule", int.class, Object.class);

        for (int usage : usages) {
            AudioAttributes attributes = new AudioAttributes.Builder().setUsage(usage).build();
            // audioMixingRuleBuilder.addMixRule(AudioMixingRule.RULE_MATCH_ATTRIBUTE_USAGE, attributes);
            addMixRuleMethod.invoke(audioMixingRuleBuilder, ruleMatchAttributeUsageConstant, attributes);
        }

        if (uids != null) {
            // An app must match one of the uids and one of the usages
            int ruleMatchUidConstant = audioMixingRuleClass.getField("RULE_MATCH_UID").getInt(null);
            for (int uid : uids.length == 0 ? new int[] {NOBODY} : uids) {
                addMixRuleMethod.invoke(audioMixingRuleBuilder, ruleMatchUidConstant, uid);
            }
        }

        // return builder.build();
        return audioMixingRuleBuilderClass.getMethod("build").invoke(audioMixingRuleBuilder);
    }

    /**
     * The recorder keeps running and only its rule changes, because a new recorder takes longer. While the device plays the sound, only
     * the apps in {@code uids} are captured, so that they are silent on the device. Takes 0.1 to 0.2 seconds.
     */
    private void switchTo(boolean onDevice, int[] uids) {
        try {
            Object rule = createMixingRule(onDevice ? uids : null);
            // audioPolicy.updateMixingRules(List.of(Pair.create(audioMix, rule))), since Android 15
            int result = (int) audioPolicyClass.getMethod("updateMixingRules", List.class)
                    .invoke(audioPolicy, Collections.singletonList(new Pair<>(audioMix, rule)));
            if (result != 0) {
                Ln.w("Could not switch the sound: updateMixingRules() returned " + result);
            }
        } catch (ReflectiveOperationException e) {
            Ln.e("Could not switch the sound", e);
        }
    }

    @TargetApi(AndroidVersions.API_26_ANDROID_8_0)
    @SuppressLint("PrivateApi")
    private AudioRecord createAudioRecord() throws AudioCaptureException {
        // See <https://github.com/Genymobile/scrcpy/issues/4380>
        try {
            Class<?> audioMixingRuleClass = Class.forName("android.media.audiopolicy.AudioMixingRule");
            Object audioMixingRule = createMixingRule(null);

            Class<?> audioMixClass = Class.forName("android.media.audiopolicy.AudioMix");
            Class<?> audioMixBuilderClass = Class.forName("android.media.audiopolicy.AudioMix$Builder");

            // AudioMix.Builder audioMixBuilder = new AudioMix.Builder(audioMixingRule);
            Object audioMixBuilder = audioMixBuilderClass.getConstructor(audioMixingRuleClass).newInstance(audioMixingRule);

            // audioMixBuilder.setFormat(createAudioFormat());
            Method setFormat = audioMixBuilder.getClass().getMethod("setFormat", AudioFormat.class);
            setFormat.invoke(audioMixBuilder, AudioConfig.createAudioFormat());

            String routeFlagName = keepPlayingOnDevice ? "ROUTE_FLAG_LOOP_BACK_RENDER" : "ROUTE_FLAG_LOOP_BACK";
            int routeFlags = audioMixClass.getField(routeFlagName).getInt(null);

            // audioMixBuilder.setRouteFlags(routeFlag);
            Method setRouteFlags = audioMixBuilder.getClass().getMethod("setRouteFlags", int.class);
            setRouteFlags.invoke(audioMixBuilder, routeFlags);

            // AudioMix audioMix = audioMixBuilder.build();
            @SuppressWarnings("checkstyle:HiddenField")
            Object audioMix = audioMixBuilderClass.getMethod("build").invoke(audioMixBuilder);

            audioPolicyClass = Class.forName("android.media.audiopolicy.AudioPolicy");
            Class<?> audioPolicyBuilderClass = Class.forName("android.media.audiopolicy.AudioPolicy$Builder");

            // AudioPolicy.Builder audioPolicyBuilder = new AudioPolicy.Builder();
            Object audioPolicyBuilder = audioPolicyBuilderClass.getConstructor(Context.class).newInstance(FakeContext.get());

            // audioPolicyBuilder.addMix(audioMix);
            Method addMixMethod = audioPolicyBuilderClass.getMethod("addMix", audioMixClass);
            addMixMethod.invoke(audioPolicyBuilder, audioMix);

            // AudioPolicy audioPolicy = audioPolicyBuilder.build();
            @SuppressWarnings("checkstyle:HiddenField")
            Object audioPolicy = audioPolicyBuilderClass.getMethod("build").invoke(audioPolicyBuilder);

            // AudioManager.registerAudioPolicyStatic(audioPolicy);
            Method registerAudioPolicyStaticMethod = AudioManager.class.getDeclaredMethod("registerAudioPolicyStatic", audioPolicyClass);
            registerAudioPolicyStaticMethod.setAccessible(true);
            int result = (int) registerAudioPolicyStaticMethod.invoke(null, audioPolicy);
            if (result != 0) {
                throw new RuntimeException("registerAudioPolicy() returned " + result);
            }

            // Keep the AudioPolicy instance to unregister on stop()
            this.audioPolicy = audioPolicy;
            this.audioMix = audioMix;

            // audioPolicy.createAudioRecordSink(audioPolicy);
            Method createAudioRecordSinkClass = audioPolicyClass.getMethod("createAudioRecordSink", audioMixClass);
            return (AudioRecord) createAudioRecordSinkClass.invoke(audioPolicy, audioMix);
        } catch (Exception e) {
            Ln.e("Could not capture audio playback", e);
            throw new AudioCaptureException();
        }
    }

    @Override
    public void checkCompatibility() throws AudioCaptureException {
        if (Build.VERSION.SDK_INT < AndroidVersions.API_33_ANDROID_13) {
            Ln.w("Audio disabled: audio playback capture source not supported before Android 13");
            throw new AudioCaptureException();
        }
    }

    @Override
    public void start() throws AudioCaptureException {
        recorder = createAudioRecord();
        recorder.startRecording();
        reader = new AudioRecordReader(recorder);
        if (audioSwitch != null) {
            audioSwitch.start(this::switchTo);
        }
    }

    @Override
    public void stop() {
        if (audioSwitch != null) {
            audioSwitch.stop();
        }
        if (recorder != null) {
            // Will call .stop() if necessary, without throwing an IllegalStateException
            recorder.release();
        }
        if (audioPolicy != null) {
            unregisterAudioPolicy();
        }
    }

    @SuppressLint("PrivateApi")
    private void unregisterAudioPolicy() {
        try {
            // AudioManager.unregisterAudioPolicyAsyncStatic(audioPolicy);
            Method method = AudioManager.class.getDeclaredMethod("unregisterAudioPolicyAsyncStatic", audioPolicyClass);
            method.setAccessible(true);
            method.invoke(null, audioPolicy);
        } catch (ReflectiveOperationException e) {
            Ln.e("Could not unregister audio policy", e);
        }
    }

    @Override
    public void skip(ByteBuffer directBuffer) {
        reader.skip(directBuffer);
    }

    @Override
    @TargetApi(AndroidVersions.API_24_ANDROID_7_0)
    public int read(ByteBuffer outDirectBuffer, MediaCodec.BufferInfo outBufferInfo) {
        return reader.read(outDirectBuffer, outBufferInfo);
    }
}
