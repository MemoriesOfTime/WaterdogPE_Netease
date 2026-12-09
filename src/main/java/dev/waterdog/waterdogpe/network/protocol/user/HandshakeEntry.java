/*
 * Copyright 2022 WaterdogTEAM
 * Licensed under the GNU General Public License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.gnu.org/licenses/old-licenses/gpl-2.0.html
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.waterdog.waterdogpe.network.protocol.user;

import com.google.gson.JsonObject;
import dev.mot.protocol.extension.BedrockCryptoUtils;
import dev.waterdog.waterdogpe.ProxyServer;
import dev.waterdog.waterdogpe.event.defaults.PreClientDataSetEvent;
import dev.waterdog.waterdogpe.network.connection.peer.BedrockServerSession;
import dev.waterdog.waterdogpe.network.protocol.ProtocolVersion;
import lombok.Getter;
import lombok.Setter;
import org.cloudburstmc.protocol.bedrock.util.JoinAddress;

import java.security.interfaces.ECPublicKey;
import java.util.UUID;

@Getter
public class HandshakeEntry {

    private final ECPublicKey identityPublicKey;
    private final JsonObject clientData;
    private final String xuid;
    private final UUID uuid;
    private final String displayName;
    private final String minecraftId;
    private final boolean xboxAuthed;
    private final boolean isChainPayload;
    private final boolean netEaseClient;
    private final LoginData.NetEaseData netEaseData;
    /** The credentials exactly as the client sent them, kept for chain forwarding. */
    private final boolean shouldSendCertificateChain;
    @Setter
    private ProtocolVersion protocol;

    public HandshakeEntry(ECPublicKey identityPublicKey, JsonObject clientData, String xuid, UUID uuid, String displayName, String minecraftId, boolean xboxAuthed, ProtocolVersion protocol, boolean shouldSendCertificateChain, boolean isChainPayload, boolean netEaseClient, LoginData.NetEaseData netEaseData) {
        this.identityPublicKey = identityPublicKey;
        this.clientData = clientData;
        this.xuid = xuid;
        this.uuid = uuid;
        this.displayName = displayName;
        this.minecraftId = minecraftId;
        this.xboxAuthed = xboxAuthed;
        this.protocol = protocol;
        this.shouldSendCertificateChain = shouldSendCertificateChain;
        this.isChainPayload = isChainPayload;
        this.netEaseClient = netEaseClient;
        this.netEaseData = netEaseData;
    }

    public boolean isNetEaseClient() {
        return this.netEaseClient;
    }

    public LoginData buildData(BedrockServerSession session, ProxyServer proxy) {
        OfflineIdentity.stabilize(this.clientData, this.xuid, this.xboxAuthed);

        // This is first event which exposes new player connecting to proxy.
        // The purpose is to change player's client data or set encryption keypair before joining first downstream.
        PreClientDataSetEvent event = new PreClientDataSetEvent(this.clientData, this.xuid, this.uuid, this.displayName, BedrockCryptoUtils.createKeyPair(), session);
        proxy.getEventManager().callEvent(event);

        LoginData.LoginDataBuilder builder = LoginData.builder();
        builder.displayName(event.getDisplayName());
        builder.uuid(event.getUuid());
        builder.xuid(event.getXuid());
        builder.minecraftId(this.minecraftId);
        builder.xboxAuthed(this.xboxAuthed);
        builder.protocol(this.protocol);
        JoinAddress joinAddress = JoinAddress.parse(this.clientData.get("ServerAddress").getAsString(),
                proxy.getConfiguration().getBindAddress().getPort());
        builder.joinHostname(joinAddress.getHost());
        builder.joinPort(joinAddress.getPort());
        builder.address(session.getSocketAddress());
        builder.keyPair(event.getKeyPair());
        builder.clientData(this.clientData);
        builder.shouldSendCertificateChain(this.shouldSendCertificateChain);
        builder.isChainPayload(this.isChainPayload);
        builder.netEaseClient(this.netEaseClient);
        builder.netEaseData(this.netEaseData);
        if (this.clientData.has("DeviceModel")) {
            builder.deviceModel(this.clientData.get("DeviceModel").getAsString());
        }
        if (this.clientData.has("DeviceOS")) {
            builder.devicePlatform(Platform.getPlatformByID(this.clientData.get("DeviceOS").getAsInt()));
        }
        if (this.clientData.has("DeviceId")) {
            builder.deviceId(this.clientData.get("DeviceId").getAsString());
        }
        if (this.clientData.has("ViaProxyAuthToken")) {
            String token = this.clientData.get("ViaProxyAuthToken").getAsString();
            builder.javaClient(token != null && !token.isEmpty());
        }
        return builder.build();
    }

}
