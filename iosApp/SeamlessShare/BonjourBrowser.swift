import Foundation
import Network
import SharedApp

/// Recherche les appareils Seamless Share annoncés en Bonjour (« _securesh._tcp »), le même service
/// que l'app Android (NSD) et l'app Windows (JmDNS). La première recherche déclenche la demande
/// d'autorisation « Réseau local » d'iOS.
final class BonjourBrowser: NSObject, DeviceBrowser {
    private var browser: NWBrowser?
    private let queue = DispatchQueue(label: "seamlessshare.bonjour")

    func start(onUpdate: @escaping ([DiscoveryDevice]) -> Void, onError: @escaping (String) -> Void) {
        stop()
        let parameters = NWParameters()
        parameters.includePeerToPeer = false
        let browser = NWBrowser(for: .bonjourWithTXTRecord(type: "_securesh._tcp", domain: nil), using: parameters)

        browser.stateUpdateHandler = { state in
            switch state {
            case .failed(let error), .waiting(let error):
                DispatchQueue.main.async { onError(Self.message(for: error)) }
            default:
                break
            }
        }

        browser.browseResultsChangedHandler = { results, _ in
            let devices = results.compactMap { result -> DiscoveryDevice? in
                guard case let .service(name, _, _, _) = result.endpoint else { return nil }
                var platform: String? = nil
                if case let .bonjour(txt) = result.metadata {
                    platform = txt["platform"]
                }
                // L'adresse IP et le port seront résolus au moment de la connexion (prochaine version).
                return DiscoveryDevice(name: name, ip: "", port: 0, lastSeen: 0, isKnown: false, platform: platform)
            }
            .sorted { $0.name < $1.name }
            DispatchQueue.main.async { onUpdate(devices) }
        }

        browser.start(queue: queue)
        self.browser = browser
    }

    func stop() {
        browser?.cancel()
        browser = nil
    }

    private static func message(for error: NWError) -> String {
        // kDNSServiceErr_PolicyDenied (-65570) : l'utilisateur a refusé l'accès au réseau local.
        if case let .dns(code) = error, code == -65570 {
            return "Autorisez l'accès au réseau local : Réglages › Confidentialité et sécurité › Réseau local › Seamless Share."
        }
        return "La recherche des appareils a échoué (\(error.localizedDescription)). Vérifiez que le Wi-Fi est activé."
    }
}
