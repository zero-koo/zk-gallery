#if DEBUG
    import Foundation

    /// `-fakeCrash YES` 면 앱이 앞에 꺼졌던 것으로 안다. 시뮬레이터에는 MetricKit 의 오류 보고가 오지 않는다.
    /// 모양은 iOS 26.5 시뮬레이터의 `MXDiagnosticPayload` 에서 옮겼고, 글로 된 자리마다 기록에 남으면 안 되는 것을 넣었다.
    nonisolated enum FakeCrash {
        static let secrets = ["IMG_0042", "HEIC", "여름 휴가", "/var/mobile", "37.5665", "126.9780", "KR"]

        static var payload: [AnyHashable: Any] {
            // MetricKit 처럼 수가 NSNumber 로 들어 있게 JSON 을 읽는다.
            (try? JSONSerialization.jsonObject(with: Data(json.utf8))) as? [AnyHashable: Any] ?? [:]
        }

        private static let json = """
            {
              "timeStampBegin": "2026-12-26 09:00:00",
              "timeStampEnd": "2026-12-26 09:27:26",
              "crashDiagnostics": [{
                "version": "1.0.0",
                "callStackTree": {
                  "callStackPerThread": true,
                  "callStacks": [
                    {
                      "threadAttributed": true,
                      "callStackRootFrames": [{
                        "binaryName": "Gallery", "binaryUUID": "70B89F27-1634-3580-A695-57CDB41D7743",
                        "address": 4306521864, "offsetIntoBinaryTextSegment": 123456, "sampleCount": 1,
                        "subFrames": [{
                          "binaryName": "UIKitCore", "binaryUUID": "5E27C2B9-8F0E-3D6B-9E0D-2B5F7C1A4E88",
                          "address": 7170766264, "offsetIntoBinaryTextSegment": 4567, "sampleCount": 1
                        }]
                      }]
                    },
                    {
                      "threadAttributed": false,
                      "callStackRootFrames": [{
                        "binaryName": "libsystem_kernel.dylib", "binaryUUID": "11111111-1634-3580-A695-57CDB41D7743",
                        "address": 6442450944, "offsetIntoBinaryTextSegment": 89, "sampleCount": 1
                      }]
                    }
                  ]
                },
                "diagnosticMetaData": {
                  "appVersion": "0.1.0", "appBuildVersion": "1", "bundleIdentifier": "com.zerokoo.gallery",
                  "osVersion": "iPhone OS 26.5 (23F77)", "deviceType": "iPhone18,3", "platformArchitecture": "arm64e",
                  "regionFormat": "KR", "pid": 123, "isTestFlightApp": false, "lowPowerModeEnabled": false,
                  "exceptionType": 6, "exceptionCode": 1, "signal": 5,
                  "terminationReason": "Namespace SIGNAL, Code 5 /var/mobile/Media/DCIM/100APPLE/IMG_0042.HEIC",
                  "virtualMemoryRegionInfo": "0 is not in any region. 여름 휴가",
                  "objectiveCexceptionReason": {
                    "exceptionType": "NSException", "className": "NSException", "exceptionName": "NSInvalidArgumentException",
                    "formatString": "%@ at %@", "composedMessage": "IMG_0042.HEIC at 37.5665, 126.9780",
                    "arguments": ["IMG_0042.HEIC", "37.5665, 126.9780", "여름 휴가"]
                  }
                }
              }]
            }
            """
    }
#endif
