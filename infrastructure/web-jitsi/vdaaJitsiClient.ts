/**
 * Vdaa Talk Web Audio Adapter built on https://github.com/jitsi/lib-jitsi-meet (Blueprint §8.3)
 * Keeps Vdaa Talk's custom 10-seat social audio UI independent of Jitsi Meet's default UI.
 */

export interface VdaaJitsiSessionOptions {
  domain: string; // e.g. "meet.vdaatalk.com" or "meet.ffmuc.net"
  roomName: string; // e.g. "vdaa-room-vd883921"
  jwtToken?: string;
  canPublishAudio: boolean;
  onAudioLevel?: (participantId: string, audioLevel: number) => void;
  onParticipantJoined?: (participantId: string, displayName: string) => void;
  onParticipantLeft?: (participantId: string) => void;
  onAudioMuteChanged?: (muted: boolean) => void;
  onConnectionStateChange?: (state: "connecting" | "connected" | "disconnected" | "failed") => void;
}

export class VdaaWebJitsiClient {
  private connection: any = null;
  private conference: any = null;
  private localAudioTrack: any = null;
  private remoteAudioElements = new Map<string, HTMLAudioElement>();

  async connect(JitsiMeetJS: any, opts: VdaaJitsiSessionOptions): Promise<void> {
    opts.onConnectionStateChange?.("connecting");
    JitsiMeetJS.init({ disableAudioLevels: false });

    const connectionConfig = {
      hosts: {
        domain: opts.domain,
        muc: `conference.${opts.domain}`,
      },
      serviceUrl: `wss://${opts.domain}/xmpp-websocket`,
      clientNode: "http://jitsi.org/jitsimeet",
    };

    this.connection = new JitsiMeetJS.JitsiConnection(null, opts.jwtToken ?? null, connectionConfig);

    await new Promise<void>((resolve, reject) => {
      const { JitsiConnectionEvents, JitsiConferenceEvents } = JitsiMeetJS.events;

      this.connection.addEventListener(JitsiConnectionEvents.CONNECTION_ESTABLISHED, async () => {
        this.conference = this.connection.initJitsiConference(opts.roomName, {
          openBridgeChannel: true,
          startAudioOnly: true,
          startWithVideoMuted: true,
        });

        this.conference.on(JitsiConferenceEvents.CONFERENCE_JOINED, async () => {
          opts.onConnectionStateChange?.("connected");
          await this.syncPublishingRights(JitsiMeetJS, opts.canPublishAudio);
          resolve();
        });

        this.conference.on(JitsiConferenceEvents.CONFERENCE_FAILED, (err: unknown) => {
          opts.onConnectionStateChange?.("failed");
          reject(err);
        });

        this.conference.on(JitsiConferenceEvents.USER_JOINED, (id: string, user: any) => {
          opts.onParticipantJoined?.(id, user?.getDisplayName?.() || "Speaker");
        });

        this.conference.on(JitsiConferenceEvents.USER_LEFT, (id: string) => {
          this.detachRemoteTrack(id);
          opts.onParticipantLeft?.(id);
        });

        this.conference.on(JitsiConferenceEvents.TRACK_ADDED, (track: any) => {
          if (!track.isLocal() && track.getType() === "audio") {
            const participantId = track.getParticipantId();
            const audio = document.createElement("audio");
            audio.autoplay = true;
            track.attach(audio);
            this.remoteAudioElements.set(participantId, audio);
          }
        });

        this.conference.on(JitsiConferenceEvents.TRACK_REMOVED, (track: any) => {
          if (!track.isLocal() && track.getType() === "audio") {
            this.detachRemoteTrack(track.getParticipantId());
          }
        });

        this.conference.on(JitsiConferenceEvents.TRACK_MUTE_CHANGED, (track: any) => {
          if (track.isLocal()) {
            opts.onAudioMuteChanged?.(track.isMuted());
          }
        });

        this.conference.on(JitsiConferenceEvents.TRACK_AUDIO_LEVEL_CHANGED, (id: string, level: number) => {
          opts.onAudioLevel?.(id, level);
        });

        this.conference.join();
      });

      this.connection.addEventListener(JitsiConnectionEvents.CONNECTION_FAILED, (err: unknown) => {
        opts.onConnectionStateChange?.("failed");
        reject(err);
      });

      this.connection.addEventListener(JitsiConnectionEvents.CONNECTION_DISCONNECTED, () => {
        opts.onConnectionStateChange?.("disconnected");
      });

      this.connection.connect();
    });
  }

  async syncPublishingRights(JitsiMeetJS: any, canPublishAudio: boolean): Promise<void> {
    if (!this.conference) return;
    if (canPublishAudio) {
      if (!this.localAudioTrack) {
        const tracks = await JitsiMeetJS.createLocalTracks({ devices: ["audio"] });
        this.localAudioTrack = tracks[0];
        if (this.localAudioTrack) {
          await this.conference.addTrack(this.localAudioTrack);
        }
      }
      await this.localAudioTrack?.unmute?.();
    } else if (this.localAudioTrack) {
      await this.localAudioTrack.mute();
    }
  }

  private detachRemoteTrack(participantId: string): void {
    const audio = this.remoteAudioElements.get(participantId);
    if (audio) {
      audio.srcObject = null;
      this.remoteAudioElements.delete(participantId);
    }
  }

  async dispose(): Promise<void> {
    try {
      for (const participantId of this.remoteAudioElements.keys()) {
        this.detachRemoteTrack(participantId);
      }
      await this.localAudioTrack?.dispose?.();
      await this.conference?.leave?.();
      this.connection?.disconnect?.();
    } finally {
      this.localAudioTrack = null;
      this.conference = null;
      this.connection = null;
    }
  }
}
