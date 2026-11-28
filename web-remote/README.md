# Web remote (experimental)

`index.html` is a single-file browser version of the remote. Open it in a browser on the same network as the TV, enter the TV's IP address and connect.

- Works best from a desktop browser or Android Chrome.
- The TV uses a self-signed certificate. Open `https://<TV_IP>:8002` once in the same browser and accept the warning before connecting.
- It cannot send Wake-on-LAN, and its app buttons use the WebSocket launch method, which some newer TVs ignore. The Android app is the recommended client.
- iPhone Safari is stricter about self-signed certificates and may not connect.
