import SwiftUI

struct MoreScreen: View {
    let item: MoreItem

    var body: some View {
        ScrollView {}
            .background(.surface)
            .navigationTitle(Text(item.name))
            .navigationBarTitleDisplayMode(.inline)
    }
}
