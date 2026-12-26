import SwiftUI

struct MapScreen: View {
    @Environment(Settings.self) private var settings

    var body: some View {
        content
            .toolbarVisibility(.hidden, for: .navigationBar)
    }

    @ViewBuilder private var content: some View {
        if settings.values.readsPlaces {
            Color.surface
                .ignoresSafeArea()
                .accessibilityElement()
                .accessibilityLabel(Text(.map))
        } else {
            Guide(message: .placeMessage, detail: .placePromise, action: .init(name: .placeStart) { settings.values.readsPlaces = true })
        }
    }
}
