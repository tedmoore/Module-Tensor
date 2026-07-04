MT_CavityLayer : StateSaver {
	var <cavities, <layer;

	*new {
		arg parent, layerIndex;
		^super.new.init(parent,layerIndex);
	}

	init {
		arg parent_, layerIndex;
		parent = parent_;
		layer = layerIndex;
		identifier = "layer%".format(layerIndex).asSymbol;
		parent.addSaveItem(identifier,this);

		cavities = Array.newClear(ModuleTensor.numCavitiesPerLayer);
	}
}

MT_CavityManager : StateSaver {
	classvar <numCavitiesWide = 5, <numCavitiesTall = 5;
	var <layers, <group, <view, <moduleTensor, cavityBorrows;

    save {
        var dict = super.save;
        dict[\cavityBorrows] = cavityBorrows;
        ^dict;
    }

    load {
        arg dict, mode;
        if(mode == StateSaver.systemLoad){
            cavityBorrows = dict[\cavityBorrows] ? cavityBorrows;
        };

		// TODO: update colors of buttons
		cavityBorrows.do{
			arg layer, layer_i;
			layer.do{
				arg pointing_to_this_layer, cav_i;
				layers[pointing_to_this_layer].cavities[cav_i].setLayerButton(layer_i,true);
			};
		};

		super.load(dict, mode);
    }

	*new {
		arg target, addAction, moduleTensor;
		^super.new.init(target, addAction, moduleTensor);
	}

	init {
		arg target, addAction, moduleTensor_;

		cavityBorrows = Array.fill(ModuleTensor.numLayers,{
			arg layer;
			Array.fill(ModuleTensor.numCavitiesPerLayer,{
				layer;
			})
		});

		moduleTensor = moduleTensor_;
		parent = moduleTensor;
		identifier = 'cavityManager';
		parent.addSaveItem(identifier,this);

		view = GridLayout().spacing_(0).margins_(0);

		view.addSpanning(this.createRecallButtons(17),0,0,columnSpan:5,align:\center);

		view.spacing = 0;
		view.margins = 0;

		group = Group(target,addAction);

		layers = ModuleTensor.numLayers.collect{
			arg i;
			MT_CavityLayer(this,i);
		};

		ModuleTensor.numCavitiesPerLayer.do{
			arg cavity_i;
			var row = (cavity_i / numCavitiesWide).asInteger;
			var col = cavity_i % numCavitiesTall;
			ModuleTensor.numLayers.do{
				arg layer_i;

				// we can just pass in the target here because inside of Cavity's init
				// well use the \addToTail add function so they should all end up in the right order
				var c = MT_Cavity(
					target:group,
					layer:layers[layer_i],
					cavityIndex:cavity_i,
					cavityManager:this,
					id:"cavity%".format(cavity_i).asSymbol
				);

				// add to it's layer
				layers[layer_i].cavities[cavity_i] = c;

				// add to view
				view.add(c.view,row+1,col);

				// set visible if layer 0
				if(layer_i == 0){c.active(true)}{c.active(false)};
			};
		};
	}

	setLayer {
		arg new_layer;
		layers.do{
			arg layer, li;
			layer.cavities.do{
				arg cav, ci;
				cav.active(cavityBorrows[new_layer][ci] == li);
			}
		};
	}

	borrowCavity {
		arg index, layerBeingClicked, destinationLayer;
		cavityBorrows[destinationLayer][index] = layerBeingClicked;
		moduleTensor.setLayer(moduleTensor.currentLayer);
	}

	restoreCavity {
		arg index, layer;
		cavityBorrows[layer][index] = layer;
		moduleTensor.setLayer(moduleTensor.currentLayer);
	}

	autoLayoutModuleWindows {

		/* TODO: don't cover up the top of the main ModuleTensor window */

		var maxWidth = 0;
		var y = Window.screenBounds.height - (Window.macMenuBarHeight * 3);
		var x = 0;
		cavityBorrows[moduleTensor.currentLayer].do{
			arg layer, cavity_i;
			var module = layers[layer].cavities[cavity_i].module;
			if(module.notNil){
				if(module.win.notNil){
					var height_with_name = module.win.bounds.height + Window.windowNameHeight;
					var bottom;

					if((y - height_with_name) < 0){
						y = Window.screenBounds.height - (Window.macMenuBarHeight * 3);
						x = x + maxWidth;
						maxWidth = 0;
					};

					bottom = y - height_with_name;

					module.win.bounds_(Rect(x,bottom,module.win.bounds.width,module.win.bounds.height));
					module.win.front;

					y = y - height_with_name;
					maxWidth = max(maxWidth,module.win.bounds.width);
				}
			}
		};
	}


	// routingView = UserView(win,rect);
	// routingView.drawFunc = {
	// 	if(showRouting){
	// 		var routings = List.new;
	// 		cavityBorrowStates[currentLayer].collect{
	// 			arg layer, i;
	// 			cavities[layer][i].inputBusAssign.busDict.collect{
	// 				arg ev;
	// 				var src_layer = ev.bus[0];
	// 				var src_cav = ev.bus[1];
	// 				// check to see if the src cavity is currently active on this layer
	// 				// even if it is from a different layer
	// 				if(cavityBorrowStates[currentLayer][src_cav] == src_layer){
	// 					routings.add([ev.bus[1],i]);
	// 				};
	// 			};
	// 		};
	//
	// 		Pen.width_(8);
	// 		routings.do{
	// 			arg arr;
	// 			var src = arr[0];
	// 			var dest = arr[1];
	//
	// 			// TODO: make this number not hard-coded!?
	// 			var n_across = 5;
	// 			var n_down = 5;
	//
	// 			var src_x = (src % n_across) * (cavitiesView.bounds.width / n_across) + rrand(50,80);
	// 			var src_y = (src / n_down).floor * (cavitiesView.bounds.height / n_down) + rrand(2,16);
	//
	// 			var dest_x = (dest % n_across) * (cavitiesView.bounds.width / n_across) + rrand(50,80);
	// 			var dest_y = (dest / n_down).floor * (cavitiesView.bounds.height / n_down) + rrand(2,16);
	//
	// 			Pen.color_(Color.rand.alpha_(0.85));
	// 			Pen.line(Point(src_x,src_y),Point(dest_x,dest_y));
	// 			Pen.stroke;
	// 		};
	// 	};
	// };
	// routingView.acceptsMouse_(false);

}