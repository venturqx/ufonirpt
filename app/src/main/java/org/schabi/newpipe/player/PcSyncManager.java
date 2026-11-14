package org.schabi.newpipe.player;

import static com.google.android.exoplayer2.Player.DISCONTINUITY_REASON_AUTO_TRANSITION;
import static com.google.android.exoplayer2.Player.DISCONTINUITY_REASON_REMOVE;
import static org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper.getVisionOsUserAgent;
import static org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper.isVisionOsStreamingUrl;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.PlaybackParameters;
import com.google.android.exoplayer2.Player.DiscontinuityReason;
import com.google.android.exoplayer2.Player.Events;
import com.google.android.exoplayer2.Player.Listener;
import com.google.android.exoplayer2.Player.PositionInfo;

import org.json.JSONException;
import org.json.JSONObject;
import org.schabi.newpipe.DownloaderImpl;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.VideoStream;
import org.schabi.newpipe.player.mediaitem.MediaItemTag;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Mirrors the playback state to the "pc-companion" daemon over UDP, so that a PC on the same
 * network can show the video (in mpv) while the audio keeps playing on this device.
 */
public final class PcSyncManager implements Listener {
    private static final String TAG = PcSyncManager.class.getSimpleName();

    public static final String DEFAULT_HOST = "255.255.255.255";
    private static final String HOST_PREF_KEY = "pc_sync_host";
    private static final int PORT = 44555;
    private static final long HEARTBEAT_INTERVAL_MILLIS = 2000;
    private static final long LOAD_REPEAT_DELAY_MILLIS = 400;
    private static final int PREFERRED_HEIGHT = 1080;

    @NonNull
    private final Player player;
    @NonNull
    private final Handler handler = new Handler(Looper.getMainLooper());
    @NonNull
    private final Runnable heartbeatRunnable = this::sendHeartbeat;
    @NonNull
    private final Runnable loadRunnable = this::sendLoad;

    @Nullable
    private ExecutorService executor;
    @Nullable
    private String loadedStreamUrl;

    public PcSyncManager(@NonNull final Player player) {
        this.player = player;
    }

    public boolean isEnabled() {
        return executor != null;
    }

    public void setEnabled(final boolean enabled) {
        if (enabled == isEnabled()) {
            return;
        }

        if (enabled) {
            executor = Executors.newSingleThreadExecutor();
            loadedStreamUrl = null;
            sendLoadIfStreamChanged();
            handler.postDelayed(heartbeatRunnable, HEARTBEAT_INTERVAL_MILLIS);
        } else {
            handler.removeCallbacks(heartbeatRunnable);
            handler.removeCallbacks(loadRunnable);
            send(packet("stop"));
            executor.shutdown();
            executor = null;
        }
    }

    @NonNull
    public String getHost() {
        return player.getPrefs().getString(HOST_PREF_KEY, DEFAULT_HOST);
    }

    public void setHost(@NonNull final String host) {
        final String trimmed = host.trim();
        player.getPrefs().edit()
                .putString(HOST_PREF_KEY, trimmed.isEmpty() ? DEFAULT_HOST : trimmed)
                .apply();
    }

    /*//////////////////////////////////////////////////////////////////////////
    // ExoPlayer listener
    //////////////////////////////////////////////////////////////////////////*/

    @Override
    public void onEvents(@NonNull final com.google.android.exoplayer2.Player exoPlayer,
                         @NonNull final Events events) {
        if (isEnabled()) {
            sendLoadIfStreamChanged();
        }
    }

    @Override
    public void onIsPlayingChanged(final boolean isPlaying) {
        if (isEnabled()) {
            send(statePacket("state", isPlaying));
        }
    }

    @Override
    public void onPositionDiscontinuity(@NonNull final PositionInfo oldPosition,
                                        @NonNull final PositionInfo newPosition,
                                        @DiscontinuityReason final int reason) {
        if (!isEnabled() || reason == DISCONTINUITY_REASON_AUTO_TRANSITION
                || reason == DISCONTINUITY_REASON_REMOVE) {
            return; // stream changes are handled by sending a new load packet
        }
        final JSONObject json = packet("seek");
        put(json, "position_ms", getPosition());
        send(json);
    }

    @Override
    public void onPlaybackParametersChanged(@NonNull final PlaybackParameters playbackParameters) {
        if (isEnabled()) {
            send(statePacket("state", player.isPlaying()));
        }
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Packets
    //////////////////////////////////////////////////////////////////////////*/

    private void sendHeartbeat() {
        if (!isEnabled()) {
            return;
        }
        final ExoPlayer exoPlayer = player.getExoPlayer();
        if (exoPlayer != null && loadedStreamUrl != null && exoPlayer.getPlaybackState()
                == com.google.android.exoplayer2.Player.STATE_READY) {
            send(statePacket("heartbeat", exoPlayer.isPlaying()));
        }
        handler.postDelayed(heartbeatRunnable, HEARTBEAT_INTERVAL_MILLIS);
    }

    private void sendLoadIfStreamChanged() {
        final Optional<StreamInfo> info = getCurrentStreamInfo();
        if (info.isEmpty() || info.get().getUrl().equals(loadedStreamUrl)) {
            return;
        }
        loadedStreamUrl = info.get().getUrl();
        sendLoad();
        // UDP broadcasts can get lost, and nothing else would make the PC load the video
        handler.removeCallbacks(loadRunnable);
        handler.postDelayed(loadRunnable, LOAD_REPEAT_DELAY_MILLIS);
    }

    private void sendLoad() {
        final Optional<StreamInfo> maybeInfo = getCurrentStreamInfo();
        if (!isEnabled() || maybeInfo.isEmpty()) {
            return;
        }
        final StreamInfo info = maybeInfo.get();
        String streamUrl = pickStreamUrl(info.getVideoOnlyStreams());
        if (streamUrl == null) {
            streamUrl = pickStreamUrl(info.getVideoStreams());
        }
        if (streamUrl == null) {
            streamUrl = info.getUrl(); // the PC will have to resolve the page url by itself
        }

        final JSONObject json = statePacket("load", player.getPlayWhenReady());
        put(json, "url", streamUrl);
        put(json, "page_url", info.getUrl());
        put(json, "title", info.getName());
        put(json, "user_agent", isVisionOsStreamingUrl(streamUrl)
                ? getVisionOsUserAgent(null) : DownloaderImpl.USER_AGENT);
        send(json);
    }

    @NonNull
    private JSONObject statePacket(@NonNull final String type, final boolean playing) {
        final JSONObject json = packet(type);
        put(json, "playing", playing);
        put(json, "position_ms", getPosition());
        put(json, "speed", player.getPlaybackSpeed());
        return json;
    }

    @NonNull
    private static JSONObject packet(@NonNull final String type) {
        final JSONObject json = new JSONObject();
        put(json, "type", type);
        return json;
    }

    private static void put(@NonNull final JSONObject json,
                            @NonNull final String key,
                            @NonNull final Object value) {
        try {
            json.put(key, value);
        } catch (final JSONException e) {
            Log.w(TAG, "Could not put " + key, e);
        }
    }

    private void send(@NonNull final JSONObject json) {
        final ExecutorService currentExecutor = executor;
        if (currentExecutor == null) {
            return;
        }
        final String host = getHost();
        final byte[] data = json.toString().getBytes(StandardCharsets.UTF_8);
        currentExecutor.execute(() -> {
            try (DatagramSocket socket = new DatagramSocket()) {
                socket.setBroadcast(true);
                socket.send(new DatagramPacket(data, data.length,
                        InetAddress.getByName(host), PORT));
            } catch (final IOException | RuntimeException e) {
                Log.w(TAG, "Could not send packet to " + host, e);
            }
        });
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Utils
    //////////////////////////////////////////////////////////////////////////*/

    private long getPosition() {
        final ExoPlayer exoPlayer = player.getExoPlayer();
        return exoPlayer == null ? 0 : Math.max(exoPlayer.getCurrentPosition(), 0);
    }

    @NonNull
    private Optional<StreamInfo> getCurrentStreamInfo() {
        final ExoPlayer exoPlayer = player.getExoPlayer();
        if (exoPlayer == null) {
            return Optional.empty();
        }
        return MediaItemTag.from(exoPlayer.getCurrentMediaItem())
                .flatMap(MediaItemTag::getMaybeStreamInfo);
    }

    /**
     * @param streams the streams to choose from
     * @return the url of the progressive stream closest to {@link #PREFERRED_HEIGHT} without going
     *         over it if possible, or {@code null} if there is no progressive stream
     */
    @Nullable
    private static String pickStreamUrl(@NonNull final List<VideoStream> streams) {
        return streams.stream()
                .filter(stream -> stream.isUrl()
                        && stream.getDeliveryMethod() == DeliveryMethod.PROGRESSIVE_HTTP)
                .max(Comparator
                        .<VideoStream>comparingInt(stream -> {
                            final int height = getHeight(stream);
                            return height <= PREFERRED_HEIGHT ? height : -height;
                        })
                        .thenComparingInt(VideoStream::getFps)
                        .thenComparingInt(VideoStream::getBitrate))
                .map(VideoStream::getContent)
                .orElse(null);
    }

    private static int getHeight(@NonNull final VideoStream stream) {
        if (stream.getHeight() > 0) {
            return stream.getHeight();
        }
        try {
            return Integer.parseInt(stream.getResolution().replaceFirst("\\D.*$", ""));
        } catch (final NumberFormatException e) {
            return 0;
        }
    }
}
