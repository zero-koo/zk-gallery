import SwiftUI

struct MapScreen: View {
    var body: some View {
        Color.surface
            .ignoresSafeArea()
            .accessibilityElement()
            .accessibilityLabel(Text(.map))
            .toolbarVisibility(.hidden, for: .navigationBar)
    }
}
