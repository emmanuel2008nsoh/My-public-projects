package com.example.utils

const val SERVER_PYTHON_SCRIPT = """# remote_server.py
# Save this file on your computer as "remote_server.py"
# 
# Prerequisites:
# 1. Install Python (v3.x suggested) on your computer
# 2. Install dependency: pip install pyautogui
# 3. Run the script: python remote_server.py

import socket
import pyautogui
import sys

# Disable pyautogui fail-safe to let mouse reach edges of screens easily
pyautogui.FAILSAFE = False

PORT = 8080      # Change this if port conflict occurs
HOST = '0.0.0.0' # Matches all network interfaces

print("=========================================")
print(" REMOTE TRACKPAD & KEYBOARD SERVER       ")
print("=========================================")

# Attempt to print the machine's local IP address
try:
    hostname = socket.gethostname()
    local_ips = socket.gethostbyname_ex(hostname)[2]
    # Filter and prioritize real LAN IPs over localhost/loopbacks
    active_ips = [ip for ip in local_ips if not ip.startswith("127.")]
    print("Run the app on your phone and connect to one of these IPs:")
    for ip in active_ips:
        print(f" -> {ip}")
    if not active_ips:
        # Fallback host lookup
        print(f" -> {socket.gethostbyname(hostname)}")
except Exception as e:
    print("Could not auto-determine IP addresses. Please run your network adapter details to find your local IP.")

print(f" -> Listening port: {PORT}")
print("=========================================")
print("Waiting for smartphone connection...")

server_socket = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
server_socket.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)

try:
    server_socket.bind((HOST, PORT))
    server_socket.listen(1)
except Exception as e:
    print(f"Error: Could not bind server to port {PORT}. {e}")
    sys.exit(1)

while True:
    try:
        conn, addr = server_socket.accept()
        print(f"\n[CONNECTED] Phone connected from: {addr[0]}")
        buffer = ""
        while True:
            data = conn.recv(1024)
            if not data:
                print(f"[DISCONNECTED] Phone disconnected.")
                break
            
            buffer += data.decode('utf-8', errors='ignore')
            while '\n' in buffer:
                line, buffer = buffer.split('\n', 1)
                line = line.strip()
                if not line:
                    continue
                
                try:
                    parts = line.split(':', 1)
                    cmd = parts[0]
                    args = parts[1] if len(parts) > 1 else ""
                    
                    if cmd == "MOVE":
                        dx, dy = map(float, args.split(','))
                        pyautogui.moveRel(dx, dy)
                    elif cmd == "CLICK":
                        if args == "L":
                            pyautogui.click()
                        elif args == "R":
                            pyautogui.rightClick()
                        elif args == "DOUBLE":
                            pyautogui.doubleClick()
                    elif cmd == "SCROLL":
                        dy = float(args)
                        # Scroll multiplier
                        pyautogui.scroll(int(dy * 10))
                    elif cmd == "TEXT":
                        pyautogui.write(args)
                    elif cmd == "KEY":
                        pyautogui.press(args)
                    elif cmd == "KEY_DOWN":
                        pyautogui.keyDown(args)
                    elif cmd == "KEY_UP":
                        pyautogui.keyUp(args)
                except Exception as e:
                    print(f"Error processing command '{line}': {e}")
                    
    except KeyboardInterrupt:
        print("\nStopping server...")
        break
    except Exception as e:
        print(f"Connection error: {e}")

server_socket.close()
"""
